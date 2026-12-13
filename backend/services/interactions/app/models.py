from datetime import datetime, timezone

from sqlalchemy import UniqueConstraint
from sqlmodel import Field, SQLModel


def utcnow() -> datetime:
    return datetime.now(timezone.utc).replace(tzinfo=None)


class Comment(SQLModel, table=True):
    id: int | None = Field(default=None, primary_key=True)
    post_id: int = Field(index=True)
    user_id: int
    username: str
    text: str = Field(max_length=500)
    created_at: datetime = Field(default_factory=utcnow)


class Rating(SQLModel, table=True):
    __table_args__ = (UniqueConstraint("post_id", "user_id"),)

    id: int | None = Field(default=None, primary_key=True)
    post_id: int = Field(index=True)
    user_id: int = Field(index=True)
    stars: int = Field(ge=1, le=5)
    updated_at: datetime = Field(default_factory=utcnow)


class Reaction(SQLModel, table=True):
    __table_args__ = (UniqueConstraint("post_id", "user_id"),)

    id: int | None = Field(default=None, primary_key=True)
    post_id: int = Field(index=True)
    user_id: int = Field(index=True)
    value: int
    updated_at: datetime = Field(default_factory=utcnow)


class View(SQLModel, table=True):
    id: int | None = Field(default=None, primary_key=True)
    post_id: int = Field(index=True)
    user_id: int | None = None
    created_at: datetime = Field(default_factory=utcnow, index=True)


class CommentIn(SQLModel):
    text: str = Field(min_length=1, max_length=500)


class RatingIn(SQLModel):
    stars: int = Field(ge=1, le=5)


class ReactionIn(SQLModel):
    value: int = Field(description="1 = like, -1 = dislike")


class PostSummary(SQLModel):
    post_id: int
    views: int
    likes: int
    dislikes: int
    comments: int
    rating_avg: float
    rating_count: int
    rating_histogram: dict[int, int]
    my_rating: int | None = None
    my_reaction: int | None = None


class DayCount(SQLModel):
    day: str
    count: int


class StatsOut(SQLModel):
    totals: PostSummary
    per_post: list[PostSummary]
    views_per_day: list[DayCount]
