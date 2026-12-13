import logging
import os

import httpx

USERS_URL = os.environ.get("USERS_URL", "http://users:8000")
NOTIFICATIONS_URL = os.environ.get("NOTIFICATIONS_URL", "http://notifications:8000")
TIMEOUT = 2.0

log = logging.getLogger("uvicorn.error")


class UserNotFound(Exception):
    pass


def get_username(user_id: int) -> str | None:
    try:
        response = httpx.get(f"{USERS_URL}/users/{user_id}", timeout=TIMEOUT)
    except httpx.HTTPError as e:
        log.warning("users service unreachable: %s", e)
        return None
    if response.status_code == 404:
        raise UserNotFound()
    if response.status_code != 200:
        return None
    return response.json()["username"]


def notify(user_ids: list[int], type_: str, text: str, **extra) -> None:
    if not user_ids:
        return
    try:
        httpx.post(f"{NOTIFICATIONS_URL}/internal/notify",
                   json={"user_ids": user_ids, "type": type_, "text": text, **extra},
                   timeout=TIMEOUT).raise_for_status()
    except httpx.HTTPError as e:
        log.warning("could not send notification: %s", e)
