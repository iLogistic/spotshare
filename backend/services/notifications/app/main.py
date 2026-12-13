from contextlib import asynccontextmanager

from fastapi import Depends, FastAPI, HTTPException, Query
from sqlmodel import Session, col, func, select

from .db import get_session, init_db
from .models import TYPES, Notification, NotifyIn, UnreadOut
from .security import CurrentUser, get_current_user


@asynccontextmanager
async def lifespan(app: FastAPI):
    init_db()
    yield


app = FastAPI(title="SpotShare - Notifications Service", version="1.0", lifespan=lifespan)


@app.get("/health")
def health():
    return {"status": "ok", "service": "notifications"}


@app.get("/notifications", response_model=list[Notification])
def my_notifications(
    after_id: int | None = Query(default=None, description="poll: only ids greater than this"),
    limit: int = Query(default=50, ge=1, le=100),
    me: CurrentUser = Depends(get_current_user),
    session: Session = Depends(get_session),
):
    stmt = select(Notification).where(Notification.user_id == me.id)
    if after_id is None:
        stmt = stmt.order_by(col(Notification.id).desc())
    else:
        stmt = stmt.where(Notification.id > after_id).order_by(Notification.id)
    return session.exec(stmt.limit(limit)).all()


@app.get("/notifications/unread-count", response_model=UnreadOut)
def unread_count(me: CurrentUser = Depends(get_current_user),
                 session: Session = Depends(get_session)):
    unread = session.exec(
        select(func.count()).select_from(Notification)
        .where(Notification.user_id == me.id, col(Notification.read).is_(False))
    ).one()
    latest = session.exec(
        select(func.max(Notification.id)).where(Notification.user_id == me.id)
    ).one()
    return UnreadOut(unread=unread, latest_id=latest or 0)


@app.post("/notifications/{notification_id}/read", status_code=204)
def mark_read(notification_id: int, me: CurrentUser = Depends(get_current_user),
              session: Session = Depends(get_session)):
    n = session.get(Notification, notification_id)
    if n is None or n.user_id != me.id:
        raise HTTPException(status_code=404, detail="Notification not found")
    n.read = True
    session.add(n)
    session.commit()


@app.post("/notifications/read-all", status_code=204)
def mark_all_read(me: CurrentUser = Depends(get_current_user),
                  session: Session = Depends(get_session)):
    unread = session.exec(
        select(Notification).where(Notification.user_id == me.id, col(Notification.read).is_(False))
    ).all()
    for n in unread:
        n.read = True
        session.add(n)
    session.commit()


@app.post("/internal/notify", status_code=204)
def notify(body: NotifyIn, session: Session = Depends(get_session)):
    if body.type not in TYPES:
        raise HTTPException(status_code=422, detail=f"type must be one of {TYPES}")
    for user_id in set(body.user_ids):
        if user_id == body.actor_id:
            continue
        session.add(Notification(
            user_id=user_id, type=body.type, text=body.text[:200], post_id=body.post_id,
            actor_id=body.actor_id, actor_username=body.actor_username,
        ))
    session.commit()
