from datetime import datetime, timezone

from sqlmodel import Field, SQLModel

TYPES = ("new_post", "comment", "rating", "like", "follow", "message", "share")


def utcnow() -> datetime:
    return datetime.now(timezone.utc).replace(tzinfo=None)


class Notification(SQLModel, table=True):
    id: int | None = Field(default=None, primary_key=True)
    user_id: int = Field(index=True)
    type: str
    text: str = Field(max_length=200)
    post_id: int | None = None
    actor_id: int | None = None
    actor_username: str | None = None
    read: bool = False
    created_at: datetime = Field(default_factory=utcnow)


class NotifyIn(SQLModel):
    user_ids: list[int]
    type: str
    text: str
    post_id: int | None = None
    actor_id: int | None = None
    actor_username: str | None = None


class UnreadOut(SQLModel):
    unread: int
    latest_id: int
