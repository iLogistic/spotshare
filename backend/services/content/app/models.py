from datetime import datetime, timezone

from sqlmodel import Field, SQLModel

CATEGORIES = {
    "food": "Food & Drinks",
    "nature": "Nature",
    "urban": "Urban",
    "culture": "Culture",
    "nightlife": "Nightlife",
    "sports": "Sports",
}

POST_TYPES = ("photo", "note")

SOURCES = ("camera", "gallery", "text")


def utcnow() -> datetime:
    return datetime.now(timezone.utc).replace(tzinfo=None)


class Post(SQLModel, table=True):
    id: int | None = Field(default=None, primary_key=True)
    author_id: int = Field(index=True)
    author_username: str
    type: str = Field(index=True)
    category: str = Field(index=True)
    title: str = Field(max_length=80)
    body: str = Field(default="", max_length=1000)
    image_file: str | None = None
    thumb_file: str | None = None
    source: str = "text"

    latitude: float | None = None
    longitude: float | None = None
    device_tilt: float | None = None

    views: int = 0
    likes: int = 0
    dislikes: int = 0
    comments: int = 0
    rating_sum: int = 0
    rating_count: int = 0

    created_at: datetime = Field(default_factory=utcnow, index=True)


class PostOut(SQLModel):
    id: int
    author_id: int
    author_username: str
    type: str
    category: str
    title: str
    body: str
    image_url: str | None
    thumb_url: str | None
    source: str
    latitude: float | None
    longitude: float | None
    device_tilt: float | None
    views: int
    likes: int
    dislikes: int
    comments: int
    rating_avg: float
    rating_count: int
    created_at: datetime


class FeedOut(SQLModel):
    mode: str
    degraded: bool
    posts: list[PostOut]


class CountersIn(SQLModel):
    views: int
    likes: int
    dislikes: int
    comments: int
    rating_sum: int
    rating_count: int


def to_out(post: Post) -> PostOut:
    return PostOut(
        id=post.id,
        author_id=post.author_id,
        author_username=post.author_username,
        type=post.type,
        category=post.category,
        title=post.title,
        body=post.body,
        image_url=f"/media/{post.image_file}" if post.image_file else None,
        thumb_url=f"/media/{post.thumb_file}" if post.thumb_file else None,
        source=post.source,
        latitude=post.latitude,
        longitude=post.longitude,
        device_tilt=post.device_tilt,
        views=post.views,
        likes=post.likes,
        dislikes=post.dislikes,
        comments=post.comments,
        rating_avg=round(post.rating_sum / post.rating_count, 2) if post.rating_count else 0.0,
        rating_count=post.rating_count,
        created_at=post.created_at,
    )
