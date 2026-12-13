from contextlib import asynccontextmanager

from fastapi import BackgroundTasks, Depends, FastAPI, HTTPException, Query
from sqlmodel import Session, and_, col, func, or_, select

from . import clients
from .db import get_session, init_db
from .models import (
    Conversation, FavoriteList, Follow, FollowSummary, ListIn, ListItem, ListItemIn, ListOut,
    Message, MessageIn, ShareIn, UserRef,
)
from .security import CurrentUser, get_current_user, get_optional_user


@asynccontextmanager
async def lifespan(app: FastAPI):
    init_db()
    yield


app = FastAPI(title="SpotShare - Social Service", version="1.0", lifespan=lifespan)


@app.get("/health")
def health():
    return {"status": "ok", "service": "social"}


def resolve_username(session: Session, user_id: int) -> str:
    try:
        name = clients.get_username(user_id)
    except clients.UserNotFound:
        raise HTTPException(status_code=404, detail="User not found")
    if name:
        return name

    known = session.exec(select(Follow.followee_username).where(Follow.followee_id == user_id)).first() \
        or session.exec(select(Follow.follower_username).where(Follow.follower_id == user_id)).first() \
        or session.exec(select(Message.sender_username).where(Message.sender_id == user_id)).first() \
        or session.exec(select(Message.recipient_username).where(Message.recipient_id == user_id)).first()
    if known:
        return known
    raise HTTPException(status_code=503, detail="Can't reach the users service right now, try again later")


@app.post("/social/follow/{user_id}", response_model=FollowSummary)
def follow(
    user_id: int,
    background: BackgroundTasks,
    me: CurrentUser = Depends(get_current_user),
    session: Session = Depends(get_session),
):
    if user_id == me.id:
        raise HTTPException(status_code=422, detail="You can't follow yourself")
    existing = session.exec(
        select(Follow).where(Follow.follower_id == me.id, Follow.followee_id == user_id)
    ).first()
    if existing is None:
        session.add(Follow(
            follower_id=me.id, follower_username=me.username,
            followee_id=user_id, followee_username=resolve_username(session, user_id),
        ))
        session.commit()
        background.add_task(clients.notify, [user_id], "follow",
                            f"{me.username} started following you",
                            actor_id=me.id, actor_username=me.username)
    return follow_summary(user_id, me, session)


@app.delete("/social/follow/{user_id}", response_model=FollowSummary)
def unfollow(
    user_id: int,
    me: CurrentUser = Depends(get_current_user),
    session: Session = Depends(get_session),
):
    existing = session.exec(
        select(Follow).where(Follow.follower_id == me.id, Follow.followee_id == user_id)
    ).first()
    if existing:
        session.delete(existing)
        session.commit()
    return follow_summary(user_id, me, session)


@app.get("/social/users/{user_id}/summary", response_model=FollowSummary)
def follow_summary(
    user_id: int,
    me: CurrentUser | None = Depends(get_optional_user),
    session: Session = Depends(get_session),
):
    followers = session.exec(
        select(func.count()).select_from(Follow).where(Follow.followee_id == user_id)).one()
    following = session.exec(
        select(func.count()).select_from(Follow).where(Follow.follower_id == user_id)).one()
    is_following = None
    if me:
        is_following = session.exec(
            select(Follow).where(Follow.follower_id == me.id, Follow.followee_id == user_id)
        ).first() is not None
    return FollowSummary(user_id=user_id, followers=followers, following=following,
                         is_following=is_following)


@app.get("/social/users/{user_id}/followers", response_model=list[UserRef])
def followers(user_id: int, session: Session = Depends(get_session)):
    rows = session.exec(select(Follow).where(Follow.followee_id == user_id)).all()
    return [UserRef(id=f.follower_id, username=f.follower_username) for f in rows]


@app.get("/social/users/{user_id}/following", response_model=list[UserRef])
def following(user_id: int, session: Session = Depends(get_session)):
    rows = session.exec(select(Follow).where(Follow.follower_id == user_id)).all()
    return [UserRef(id=f.followee_id, username=f.followee_username) for f in rows]


def own_list(session: Session, list_id: int, me: CurrentUser) -> FavoriteList:
    fav = session.get(FavoriteList, list_id)
    if fav is None or fav.owner_id != me.id:
        raise HTTPException(status_code=404, detail="List not found")
    return fav


def list_out(session: Session, fav: FavoriteList) -> ListOut:
    post_ids = session.exec(
        select(ListItem.post_id).where(ListItem.list_id == fav.id).order_by(col(ListItem.added_at).desc())
    ).all()
    return ListOut(id=fav.id, name=fav.name, post_ids=list(post_ids), created_at=fav.created_at)


@app.get("/social/lists", response_model=list[ListOut])
def my_lists(me: CurrentUser = Depends(get_current_user), session: Session = Depends(get_session)):
    lists = session.exec(
        select(FavoriteList).where(FavoriteList.owner_id == me.id).order_by(FavoriteList.name)
    ).all()
    return [list_out(session, fav) for fav in lists]


@app.post("/social/lists", response_model=ListOut, status_code=201)
def create_list(body: ListIn, me: CurrentUser = Depends(get_current_user),
                session: Session = Depends(get_session)):
    fav = FavoriteList(owner_id=me.id, name=body.name.strip())
    session.add(fav)
    session.commit()
    session.refresh(fav)
    return list_out(session, fav)


@app.get("/social/lists/containing/{post_id}", response_model=list[int])
def lists_containing(post_id: int, me: CurrentUser = Depends(get_current_user),
                     session: Session = Depends(get_session)):
    stmt = (select(ListItem.list_id)
            .join(FavoriteList, and_(FavoriteList.id == ListItem.list_id))
            .where(FavoriteList.owner_id == me.id, ListItem.post_id == post_id))
    return session.exec(stmt).all()


@app.get("/social/lists/{list_id}", response_model=ListOut)
def get_list(list_id: int, me: CurrentUser = Depends(get_current_user),
             session: Session = Depends(get_session)):
    return list_out(session, own_list(session, list_id, me))


@app.put("/social/lists/{list_id}", response_model=ListOut)
def rename_list(list_id: int, body: ListIn, me: CurrentUser = Depends(get_current_user),
                session: Session = Depends(get_session)):
    fav = own_list(session, list_id, me)
    fav.name = body.name.strip()
    session.add(fav)
    session.commit()
    return list_out(session, fav)


@app.delete("/social/lists/{list_id}", status_code=204)
def delete_list(list_id: int, me: CurrentUser = Depends(get_current_user),
                session: Session = Depends(get_session)):
    fav = own_list(session, list_id, me)
    for item in session.exec(select(ListItem).where(ListItem.list_id == list_id)).all():
        session.delete(item)
    session.delete(fav)
    session.commit()


@app.post("/social/lists/{list_id}/items", response_model=ListOut)
def add_to_list(list_id: int, body: ListItemIn, me: CurrentUser = Depends(get_current_user),
                session: Session = Depends(get_session)):
    fav = own_list(session, list_id, me)
    exists = session.exec(
        select(ListItem).where(ListItem.list_id == list_id, ListItem.post_id == body.post_id)
    ).first()
    if exists is None:
        session.add(ListItem(list_id=list_id, post_id=body.post_id))
        session.commit()
    return list_out(session, fav)


@app.delete("/social/lists/{list_id}/items/{post_id}", response_model=ListOut)
def remove_from_list(list_id: int, post_id: int, me: CurrentUser = Depends(get_current_user),
                     session: Session = Depends(get_session)):
    fav = own_list(session, list_id, me)
    item = session.exec(
        select(ListItem).where(ListItem.list_id == list_id, ListItem.post_id == post_id)
    ).first()
    if item:
        session.delete(item)
        session.commit()
    return list_out(session, fav)


def send_message(session: Session, me: CurrentUser, to_id: int, text: str,
                 post_id: int | None) -> Message:
    if to_id == me.id:
        raise HTTPException(status_code=422, detail="You can't message yourself")
    message = Message(
        sender_id=me.id, sender_username=me.username,
        recipient_id=to_id, recipient_username=resolve_username(session, to_id),
        text=text.strip(), post_id=post_id,
    )
    session.add(message)
    return message


@app.get("/social/conversations", response_model=list[Conversation])
def conversations(me: CurrentUser = Depends(get_current_user),
                  session: Session = Depends(get_session)):
    messages = session.exec(
        select(Message)
        .where(or_(Message.sender_id == me.id, Message.recipient_id == me.id))
        .order_by(col(Message.created_at).desc())
    ).all()

    result: dict[int, Conversation] = {}
    for m in messages:
        mine = m.sender_id == me.id
        other_id = m.recipient_id if mine else m.sender_id
        if other_id not in result:
            result[other_id] = Conversation(
                user_id=other_id,
                username=m.recipient_username if mine else m.sender_username,
                last_text=m.text or "Shared a post",
                last_post_id=m.post_id,
                last_at=m.created_at,
                unread=0,
            )
        if not mine and not m.read:
            result[other_id].unread += 1
    return list(result.values())


@app.get("/social/messages/{user_id}", response_model=list[Message])
def messages_with(
    user_id: int,
    after_id: int = Query(default=0, description="only messages newer than this id"),
    me: CurrentUser = Depends(get_current_user),
    session: Session = Depends(get_session),
):
    between = or_(
        and_(Message.sender_id == me.id, Message.recipient_id == user_id),
        and_(Message.sender_id == user_id, Message.recipient_id == me.id),
    )
    messages = session.exec(
        select(Message).where(between, Message.id > after_id).order_by(Message.id)
    ).all()

    changed = False
    for m in messages:
        if m.recipient_id == me.id and not m.read:
            m.read = True
            session.add(m)
            changed = True
    if changed:
        session.commit()
        for m in messages:
            session.refresh(m)
    return messages


@app.post("/social/messages/{user_id}", response_model=Message, status_code=201)
def post_message(
    user_id: int,
    body: MessageIn,
    background: BackgroundTasks,
    me: CurrentUser = Depends(get_current_user),
    session: Session = Depends(get_session),
):
    if not body.text.strip() and body.post_id is None:
        raise HTTPException(status_code=422, detail="Message is empty")
    message = send_message(session, me, user_id, body.text, body.post_id)
    session.commit()
    session.refresh(message)
    background.add_task(clients.notify, [user_id], "message",
                        f"{me.username}: {body.text.strip()[:80] or 'shared a post with you'}",
                        post_id=body.post_id, actor_id=me.id, actor_username=me.username)
    return message


@app.post("/social/share", response_model=list[Message], status_code=201)
def share_post(
    body: ShareIn,
    background: BackgroundTasks,
    me: CurrentUser = Depends(get_current_user),
    session: Session = Depends(get_session),
):
    recipients = list(dict.fromkeys(body.to_user_ids))
    messages = [send_message(session, me, uid, body.text, body.post_id) for uid in recipients]
    session.commit()
    for m in messages:
        session.refresh(m)
    background.add_task(clients.notify, recipients, "share",
                        f"{me.username} shared a spot with you",
                        post_id=body.post_id, actor_id=me.id, actor_username=me.username)
    return messages


@app.get("/internal/users/{user_id}/following-ids", response_model=list[int])
def following_ids(user_id: int, session: Session = Depends(get_session)):
    return session.exec(select(Follow.followee_id).where(Follow.follower_id == user_id)).all()


@app.get("/internal/users/{user_id}/follower-ids", response_model=list[int])
def follower_ids(user_id: int, session: Session = Depends(get_session)):
    return session.exec(select(Follow.follower_id).where(Follow.followee_id == user_id)).all()
