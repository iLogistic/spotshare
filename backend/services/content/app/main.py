from contextlib import asynccontextmanager

from fastapi import (
    BackgroundTasks, Depends, FastAPI, File, Form, HTTPException, Query, UploadFile,
)
from fastapi.responses import FileResponse
from sqlmodel import Session, col, or_, select

from . import clients
from .db import get_session, init_db
from .media import delete_files, media_path, save_image
from .models import (
    CATEGORIES, POST_TYPES, SOURCES, CountersIn, FeedOut, Post, PostOut, to_out, utcnow,
)
from .ranking import SORTS, personal_score, sort_posts, trending_score
from .security import CurrentUser, get_current_user, get_optional_user

CANDIDATES = 1000


@asynccontextmanager
async def lifespan(app: FastAPI):
    init_db()
    yield


app = FastAPI(title="SpotShare - Content Service", version="1.0", lifespan=lifespan)


@app.get("/health")
def health():
    return {"status": "ok", "service": "content"}


@app.get("/categories")
def list_categories():
    return [{"id": key, "label": label} for key, label in CATEGORIES.items()]


def notify_followers(author_id: int, author_username: str, post_id: int, title: str):
    followers = clients.get_follower_ids(author_id)
    clients.notify(
        followers, "new_post", f"{author_username} posted a new spot: {title}",
        post_id=post_id, actor_id=author_id, actor_username=author_username,
    )


@app.post("/posts", response_model=PostOut, status_code=201)
def create_post(
    background: BackgroundTasks,
    type: str = Form(...),
    category: str = Form(...),
    title: str = Form(..., min_length=1, max_length=80),
    body: str = Form("", max_length=1000),
    source: str = Form("text"),
    latitude: float | None = Form(None, ge=-90, le=90),
    longitude: float | None = Form(None, ge=-180, le=180),
    device_tilt: float | None = Form(None),
    image: UploadFile | None = File(None),
    me: CurrentUser = Depends(get_current_user),
    session: Session = Depends(get_session),
):
    if type not in POST_TYPES:
        raise HTTPException(status_code=422, detail=f"type must be one of {POST_TYPES}")
    if category not in CATEGORIES:
        raise HTTPException(status_code=422, detail="Unknown category")
    if source not in SOURCES:
        raise HTTPException(status_code=422, detail=f"source must be one of {SOURCES}")
    if type == "photo" and image is None:
        raise HTTPException(status_code=422, detail="A photo post needs an image")

    image_file = thumb_file = None
    if type == "photo":
        image_file, thumb_file = save_image(image)

    post = Post(
        author_id=me.id,
        author_username=me.username,
        type=type,
        category=category,
        title=title.strip(),
        body=body.strip(),
        image_file=image_file,
        thumb_file=thumb_file,
        source=source if type == "photo" else "text",
        latitude=latitude,
        longitude=longitude,
        device_tilt=device_tilt,
    )
    session.add(post)
    session.commit()
    session.refresh(post)

    background.add_task(notify_followers, me.id, me.username, post.id, post.title)
    return to_out(post)


@app.delete("/posts/{post_id}", status_code=204)
def delete_post(
    post_id: int,
    me: CurrentUser = Depends(get_current_user),
    session: Session = Depends(get_session),
):
    post = session.get(Post, post_id)
    if post is None:
        raise HTTPException(status_code=404, detail="Post not found")
    if post.author_id != me.id:
        raise HTTPException(status_code=403, detail="You can only delete your own posts")
    delete_files(post.image_file, post.thumb_file)
    session.delete(post)
    session.commit()


@app.get("/posts", response_model=list[PostOut])
def list_posts(
    q: str = "",
    category: str | None = None,
    type: str | None = None,
    author_id: int | None = None,
    ids: str | None = Query(default=None, description="comma separated, e.g. 1,2,3"),
    sort: str = "recent",
    limit: int = Query(default=20, ge=1, le=100),
    offset: int = Query(default=0, ge=0),
    session: Session = Depends(get_session),
):
    if sort not in SORTS:
        raise HTTPException(status_code=422, detail=f"sort must be one of {SORTS}")

    stmt = select(Post)
    if q.strip():
        pattern = f"%{q.strip()}%"
        stmt = stmt.where(or_(col(Post.title).ilike(pattern), col(Post.body).ilike(pattern)))
    if category:
        stmt = stmt.where(Post.category == category)
    if type:
        stmt = stmt.where(Post.type == type)
    if author_id is not None:
        stmt = stmt.where(Post.author_id == author_id)
    if ids:
        try:
            id_list = [int(i) for i in ids.split(",") if i.strip()]
        except ValueError:
            raise HTTPException(status_code=422, detail="ids must be numbers")
        stmt = stmt.where(col(Post.id).in_(id_list))

    stmt = stmt.order_by(col(Post.created_at).desc()).limit(CANDIDATES)
    posts = sort_posts(list(session.exec(stmt).all()), sort)
    return [to_out(p) for p in posts[offset:offset + limit]]


@app.get("/posts/feed", response_model=FeedOut)
def feed(
    category: str | None = None,
    limit: int = Query(default=20, ge=1, le=100),
    offset: int = Query(default=0, ge=0),
    me: CurrentUser | None = Depends(get_optional_user),
    session: Session = Depends(get_session),
):
    stmt = select(Post)
    if category:
        stmt = stmt.where(Post.category == category)
    stmt = stmt.order_by(col(Post.created_at).desc()).limit(CANDIDATES)
    posts = list(session.exec(stmt).all())
    now = utcnow()

    if me is None:
        posts.sort(key=lambda p: trending_score(p, now), reverse=True)
        return FeedOut(mode="trending", degraded=False,
                       posts=[to_out(p) for p in posts[offset:offset + limit]])

    interests = clients.get_interests(me.id)
    following = clients.get_following_ids(me.id)
    degraded = interests is None or following is None

    posts = [p for p in posts if p.author_id != me.id]
    posts.sort(
        key=lambda p: personal_score(p, now, interests or set(), following or set()),
        reverse=True,
    )
    return FeedOut(mode="for_you", degraded=degraded,
                   posts=[to_out(p) for p in posts[offset:offset + limit]])


@app.get("/posts/{post_id}", response_model=PostOut)
def get_post(post_id: int, session: Session = Depends(get_session)):
    post = session.get(Post, post_id)
    if post is None:
        raise HTTPException(status_code=404, detail="Post not found")
    return to_out(post)


@app.get("/media/{name}")
def get_media(name: str):
    path = media_path(name)
    if path is None:
        raise HTTPException(status_code=404, detail="Image not found")
    return FileResponse(path, media_type="image/jpeg",
                        headers={"Cache-Control": "public, max-age=604800"})


@app.put("/internal/posts/{post_id}/counters", status_code=204)
def update_counters(post_id: int, body: CountersIn, session: Session = Depends(get_session)):
    post = session.get(Post, post_id)
    if post is None:
        raise HTTPException(status_code=404, detail="Post not found")
    for field, value in body.model_dump().items():
        setattr(post, field, value)
    session.add(post)
    session.commit()
