from contextlib import asynccontextmanager

from fastapi import Depends, FastAPI, HTTPException, Query
from sqlmodel import Session, col, select

from .db import get_session, init_db
from .models import (
    AuthOut, LoginIn, RegisterIn, UpdateMeIn, User, UserOut, clean_interests, to_out,
)
from .security import (
    CurrentUser, create_token, get_current_user, hash_password, verify_password,
)


@asynccontextmanager
async def lifespan(app: FastAPI):
    init_db()
    yield


app = FastAPI(title="SpotShare - Users Service", version="1.0", lifespan=lifespan)


@app.get("/health")
def health():
    return {"status": "ok", "service": "users"}


@app.post("/auth/register", response_model=AuthOut, status_code=201)
def register(body: RegisterIn, session: Session = Depends(get_session)):
    username = body.username.strip()
    exists = session.exec(select(User).where(User.username == username)).first()
    if exists:
        raise HTTPException(status_code=409, detail="Username already taken")
    user = User(
        username=username,
        password_hash=hash_password(body.password),
        description=body.description,
        interests=clean_interests(body.interests),
    )
    session.add(user)
    session.commit()
    session.refresh(user)
    return AuthOut(token=create_token(user.id, user.username), user=to_out(user))


@app.post("/auth/login", response_model=AuthOut)
def login(body: LoginIn, session: Session = Depends(get_session)):
    user = session.exec(select(User).where(User.username == body.username.strip())).first()
    if user is None or not verify_password(body.password, user.password_hash):
        raise HTTPException(status_code=401, detail="Wrong username or password")
    return AuthOut(token=create_token(user.id, user.username), user=to_out(user))


@app.get("/users/me", response_model=UserOut)
def get_me(me: CurrentUser = Depends(get_current_user), session: Session = Depends(get_session)):
    user = session.get(User, me.id)
    if user is None:
        raise HTTPException(status_code=404, detail="User not found")
    return to_out(user)


@app.put("/users/me", response_model=UserOut)
def update_me(
    body: UpdateMeIn,
    me: CurrentUser = Depends(get_current_user),
    session: Session = Depends(get_session),
):
    user = session.get(User, me.id)
    if user is None:
        raise HTTPException(status_code=404, detail="User not found")
    if body.description is not None:
        user.description = body.description
    if body.interests is not None:
        user.interests = clean_interests(body.interests)
    session.add(user)
    session.commit()
    session.refresh(user)
    return to_out(user)


@app.get("/users", response_model=list[UserOut])
def search_users(
    q: str = "",
    limit: int = Query(default=30, le=100),
    session: Session = Depends(get_session),
):
    stmt = select(User)
    if q.strip():
        stmt = stmt.where(col(User.username).ilike(f"%{q.strip()}%"))
    stmt = stmt.order_by(User.username).limit(limit)
    return [to_out(u) for u in session.exec(stmt).all()]


@app.get("/users/{user_id}", response_model=UserOut)
def get_user(user_id: int, session: Session = Depends(get_session)):
    user = session.get(User, user_id)
    if user is None:
        raise HTTPException(status_code=404, detail="User not found")
    return to_out(user)
