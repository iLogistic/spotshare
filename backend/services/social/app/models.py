from datetime import datetime, timezone

from sqlalchemy import UniqueConstraint
from sqlmodel import Field, SQLModel


def utcnow() -> datetime:
    return datetime.now(timezone.utc).replace(tzinfo=None)


class Follow(SQLModel, table=True):
    __table_args__ = (UniqueConstraint("follower_id", "followee_id"),)

    id: int | None = Field(default=None, primary_key=True)
    follower_id: int = Field(index=True)
    follower_username: str
    followee_id: int = Field(index=True)
    followee_username: str
    created_at: datetime = Field(default_factory=utcnow)


class FavoriteList(SQLModel, table=True):
    id: int | None = Field(default=None, primary_key=True)
    owner_id: int = Field(index=True)
    name: str = Field(max_length=40)
    created_at: datetime = Field(default_factory=utcnow)


class ListItem(SQLModel, table=True):
    __table_args__ = (UniqueConstraint("list_id", "post_id"),)

    id: int | None = Field(default=None, primary_key=True)
    list_id: int = Field(index=True)
    post_id: int
    added_at: datetime = Field(default_factory=utcnow)


class Message(SQLModel, table=True):
    id: int | None = Field(default=None, primary_key=True)
    sender_id: int = Field(index=True)
    sender_username: str
    recipient_id: int = Field(index=True)
    recipient_username: str
    text: str = Field(default="", max_length=1000)
    post_id: int | None = None
    read: bool = False
    created_at: datetime = Field(default_factory=utcnow)


class UserRef(SQLModel):
    id: int
    username: str


class FollowSummary(SQLModel):
    user_id: int
    followers: int
    following: int
    is_following: bool | None = None


class ListIn(SQLModel):
    name: str = Field(min_length=1, max_length=40)


class ListOut(SQLModel):
    id: int
    name: str
    post_ids: list[int]
    created_at: datetime


class ListItemIn(SQLModel):
    post_id: int


class MessageIn(SQLModel):
    text: str = Field(default="", max_length=1000)
    post_id: int | None = None


class ShareIn(SQLModel):
    post_id: int
    to_user_ids: list[int] = Field(min_length=1, max_length=20)
    text: str = Field(default="", max_length=1000)


class Conversation(SQLModel):
    user_id: int
    username: str
    last_text: str
    last_post_id: int | None
    last_at: datetime
    unread: int
