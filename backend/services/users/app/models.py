from datetime import datetime, timezone

from sqlmodel import Field, SQLModel

CATEGORIES = ["food", "nature", "urban", "culture", "nightlife", "sports"]


def utcnow() -> datetime:
    return datetime.now(timezone.utc).replace(tzinfo=None)


class User(SQLModel, table=True):
    id: int | None = Field(default=None, primary_key=True)
    username: str = Field(index=True, unique=True, max_length=30)
    password_hash: str
    description: str = Field(default="", max_length=280)
    interests: str = ""
    created_at: datetime = Field(default_factory=utcnow)


class RegisterIn(SQLModel):
    username: str = Field(min_length=3, max_length=30)
    password: str = Field(min_length=6, max_length=64)
    description: str = Field(default="", max_length=280)
    interests: list[str] = []


class LoginIn(SQLModel):
    username: str
    password: str


class UpdateMeIn(SQLModel):
    description: str | None = Field(default=None, max_length=280)
    interests: list[str] | None = None


class UserOut(SQLModel):
    id: int
    username: str
    description: str
    interests: list[str]
    created_at: datetime


class AuthOut(SQLModel):
    token: str
    user: UserOut


def clean_interests(items: list[str]) -> str:
    seen = dict.fromkeys(i.strip().lower() for i in items)
    return ",".join(i for i in seen if i in CATEGORIES)


def to_out(user: User) -> UserOut:
    return UserOut(
        id=user.id,
        username=user.username,
        description=user.description,
        interests=[i for i in user.interests.split(",") if i],
        created_at=user.created_at,
    )
