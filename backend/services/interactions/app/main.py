from collections import Counter
from contextlib import asynccontextmanager
from datetime import timedelta

from fastapi import BackgroundTasks, Depends, FastAPI, HTTPException, Query
from sqlmodel import Session, col, func, select

from . import clients
from .db import engine, get_session, init_db
from .models import (
    Comment, CommentIn, DayCount, PostSummary, Rating, RatingIn, Reaction, ReactionIn,
    StatsOut, View, utcnow,
)
from .security import CurrentUser, get_current_user, get_optional_user


@asynccontextmanager
async def lifespan(app: FastAPI):
    init_db()
    yield


app = FastAPI(title="SpotShare - Interactions Service", version="1.0", lifespan=lifespan)


@app.get("/health")
def health():
    return {"status": "ok", "service": "interactions"}


def summarize(session: Session, post_ids: list[int], post_id: int = 0) -> PostSummary:
    def count(model, *conditions):
        stmt = select(func.count()).select_from(model).where(col(model.post_id).in_(post_ids))
        for condition in conditions:
            stmt = stmt.where(condition)
        return session.exec(stmt).one()

    stars = session.exec(select(Rating.stars).where(col(Rating.post_id).in_(post_ids))).all()
    histogram = Counter(stars)
    return PostSummary(
        post_id=post_id,
        views=count(View),
        likes=count(Reaction, Reaction.value == 1),
        dislikes=count(Reaction, Reaction.value == -1),
        comments=count(Comment),
        rating_avg=round(sum(stars) / len(stars), 2) if stars else 0.0,
        rating_count=len(stars),
        rating_histogram={s: histogram.get(s, 0) for s in range(1, 6)},
    )


def sync_counters(post_id: int) -> None:
    with Session(engine) as session:
        s = summarize(session, [post_id], post_id)
        rating_sum = sum(k * v for k, v in s.rating_histogram.items())
    clients.push_counters(post_id, {
        "views": s.views, "likes": s.likes, "dislikes": s.dislikes,
        "comments": s.comments, "rating_sum": rating_sum, "rating_count": s.rating_count,
    })


def require_post(post_id: int) -> dict | None:
    try:
        return clients.get_post(post_id)
    except clients.PostNotFound:
        raise HTTPException(status_code=404, detail="Post not found")


def notify_author(post: dict | None, me: CurrentUser, type_: str, text: str) -> None:
    if post and post["author_id"] != me.id:
        clients.notify([post["author_id"]], type_, text, post_id=post["id"],
                       actor_id=me.id, actor_username=me.username)


@app.get("/interactions/posts/{post_id}/comments", response_model=list[Comment])
def list_comments(post_id: int, session: Session = Depends(get_session)):
    stmt = select(Comment).where(Comment.post_id == post_id).order_by(Comment.created_at)
    return session.exec(stmt).all()


@app.post("/interactions/posts/{post_id}/comments", response_model=Comment, status_code=201)
def add_comment(
    post_id: int,
    body: CommentIn,
    background: BackgroundTasks,
    me: CurrentUser = Depends(get_current_user),
    session: Session = Depends(get_session),
):
    post = require_post(post_id)
    comment = Comment(post_id=post_id, user_id=me.id, username=me.username, text=body.text.strip())
    session.add(comment)
    session.commit()
    session.refresh(comment)

    background.add_task(sync_counters, post_id)
    if post:
        background.add_task(notify_author, post, me, "comment",
                            f'{me.username} commented on "{post["title"]}"')
    return comment


@app.delete("/interactions/comments/{comment_id}", status_code=204)
def delete_comment(
    comment_id: int,
    background: BackgroundTasks,
    me: CurrentUser = Depends(get_current_user),
    session: Session = Depends(get_session),
):
    comment = session.get(Comment, comment_id)
    if comment is None:
        raise HTTPException(status_code=404, detail="Comment not found")
    if comment.user_id != me.id:
        raise HTTPException(status_code=403, detail="You can only delete your own comments")
    session.delete(comment)
    session.commit()
    background.add_task(sync_counters, comment.post_id)


@app.put("/interactions/posts/{post_id}/rating", response_model=PostSummary)
def rate(
    post_id: int,
    body: RatingIn,
    background: BackgroundTasks,
    me: CurrentUser = Depends(get_current_user),
    session: Session = Depends(get_session),
):
    post = require_post(post_id)
    rating = session.exec(
        select(Rating).where(Rating.post_id == post_id, Rating.user_id == me.id)
    ).first()
    is_new = rating is None
    if is_new:
        rating = Rating(post_id=post_id, user_id=me.id, stars=body.stars)
    else:
        rating.stars, rating.updated_at = body.stars, utcnow()
    session.add(rating)
    session.commit()

    background.add_task(sync_counters, post_id)
    if post and is_new:
        background.add_task(notify_author, post, me, "rating",
                            f'{me.username} rated "{post["title"]}" {body.stars}★')
    return post_summary(post_id, me, session)


@app.delete("/interactions/posts/{post_id}/rating", response_model=PostSummary)
def remove_rating(
    post_id: int,
    background: BackgroundTasks,
    me: CurrentUser = Depends(get_current_user),
    session: Session = Depends(get_session),
):
    rating = session.exec(
        select(Rating).where(Rating.post_id == post_id, Rating.user_id == me.id)
    ).first()
    if rating:
        session.delete(rating)
        session.commit()
        background.add_task(sync_counters, post_id)
    return post_summary(post_id, me, session)


@app.put("/interactions/posts/{post_id}/reaction", response_model=PostSummary)
def react(
    post_id: int,
    body: ReactionIn,
    background: BackgroundTasks,
    me: CurrentUser = Depends(get_current_user),
    session: Session = Depends(get_session),
):
    if body.value not in (1, -1):
        raise HTTPException(status_code=422, detail="value must be 1 (like) or -1 (dislike)")
    post = require_post(post_id)
    reaction = session.exec(
        select(Reaction).where(Reaction.post_id == post_id, Reaction.user_id == me.id)
    ).first()
    is_new_like = body.value == 1 and (reaction is None or reaction.value != 1)
    if reaction is None:
        reaction = Reaction(post_id=post_id, user_id=me.id, value=body.value)
    else:
        reaction.value, reaction.updated_at = body.value, utcnow()
    session.add(reaction)
    session.commit()

    background.add_task(sync_counters, post_id)
    if post and is_new_like:
        background.add_task(notify_author, post, me, "like",
                            f'{me.username} liked "{post["title"]}"')
    return post_summary(post_id, me, session)


@app.delete("/interactions/posts/{post_id}/reaction", response_model=PostSummary)
def remove_reaction(
    post_id: int,
    background: BackgroundTasks,
    me: CurrentUser = Depends(get_current_user),
    session: Session = Depends(get_session),
):
    reaction = session.exec(
        select(Reaction).where(Reaction.post_id == post_id, Reaction.user_id == me.id)
    ).first()
    if reaction:
        session.delete(reaction)
        session.commit()
        background.add_task(sync_counters, post_id)
    return post_summary(post_id, me, session)


@app.post("/interactions/posts/{post_id}/view", status_code=204)
def register_view(
    post_id: int,
    background: BackgroundTasks,
    me: CurrentUser | None = Depends(get_optional_user),
    session: Session = Depends(get_session),
):
    session.add(View(post_id=post_id, user_id=me.id if me else None))
    session.commit()
    background.add_task(sync_counters, post_id)


@app.get("/interactions/posts/{post_id}/summary", response_model=PostSummary)
def post_summary(
    post_id: int,
    me: CurrentUser | None = Depends(get_optional_user),
    session: Session = Depends(get_session),
):
    summary = summarize(session, [post_id], post_id)
    if me:
        summary.my_rating = session.exec(
            select(Rating.stars).where(Rating.post_id == post_id, Rating.user_id == me.id)
        ).first()
        summary.my_reaction = session.exec(
            select(Reaction.value).where(Reaction.post_id == post_id, Reaction.user_id == me.id)
        ).first()
    return summary


@app.get("/interactions/stats", response_model=StatsOut)
def stats(
    post_ids: str = Query(description="comma separated post ids, e.g. 1,2,3"),
    days: int = Query(default=14, ge=1, le=90),
    session: Session = Depends(get_session),
):
    try:
        ids = [int(i) for i in post_ids.split(",") if i.strip()]
    except ValueError:
        raise HTTPException(status_code=422, detail="post_ids must be numbers")
    if not ids:
        raise HTTPException(status_code=422, detail="post_ids is empty")

    start = (utcnow() - timedelta(days=days - 1)).replace(hour=0, minute=0, second=0, microsecond=0)
    view_times = session.exec(
        select(View.created_at).where(col(View.post_id).in_(ids), View.created_at >= start)
    ).all()
    per_day = Counter(t.strftime("%Y-%m-%d") for t in view_times)
    days_list = [(start + timedelta(days=i)).strftime("%Y-%m-%d") for i in range(days)]

    return StatsOut(
        totals=summarize(session, ids),
        per_post=[summarize(session, [i], i) for i in ids],
        views_per_day=[DayCount(day=d, count=per_day.get(d, 0)) for d in days_list],
    )
