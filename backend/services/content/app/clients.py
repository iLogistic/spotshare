import logging
import os

import httpx

USERS_URL = os.environ.get("USERS_URL", "http://users:8000")
SOCIAL_URL = os.environ.get("SOCIAL_URL", "http://social:8000")
NOTIFICATIONS_URL = os.environ.get("NOTIFICATIONS_URL", "http://notifications:8000")
TIMEOUT = 2.0

log = logging.getLogger("uvicorn.error")


def _get(url: str):
    try:
        response = httpx.get(url, timeout=TIMEOUT)
        response.raise_for_status()
        return response.json()
    except (httpx.HTTPError, ValueError) as e:
        log.warning("GET %s failed: %s", url, e)
        return None


def _post(url: str, payload: dict) -> bool:
    try:
        httpx.post(url, json=payload, timeout=TIMEOUT).raise_for_status()
        return True
    except httpx.HTTPError as e:
        log.warning("POST %s failed: %s", url, e)
        return False


def get_interests(user_id: int) -> set[str] | None:
    user = _get(f"{USERS_URL}/users/{user_id}")
    return set(user["interests"]) if user else None


def get_following_ids(user_id: int) -> set[int] | None:
    ids = _get(f"{SOCIAL_URL}/internal/users/{user_id}/following-ids")
    return set(ids) if ids is not None else None


def get_follower_ids(user_id: int) -> list[int]:
    return _get(f"{SOCIAL_URL}/internal/users/{user_id}/follower-ids") or []


def notify(user_ids: list[int], type_: str, text: str, **extra) -> None:
    if user_ids:
        _post(f"{NOTIFICATIONS_URL}/internal/notify",
              {"user_ids": user_ids, "type": type_, "text": text, **extra})
