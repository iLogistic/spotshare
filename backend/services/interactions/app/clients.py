import logging
import os

import httpx

CONTENT_URL = os.environ.get("CONTENT_URL", "http://content:8000")
NOTIFICATIONS_URL = os.environ.get("NOTIFICATIONS_URL", "http://notifications:8000")
TIMEOUT = 2.0

log = logging.getLogger("uvicorn.error")


class PostNotFound(Exception):
    pass


def get_post(post_id: int) -> dict | None:
    try:
        response = httpx.get(f"{CONTENT_URL}/posts/{post_id}", timeout=TIMEOUT)
    except httpx.HTTPError as e:
        log.warning("content service unreachable: %s", e)
        return None
    if response.status_code == 404:
        raise PostNotFound()
    if response.status_code != 200:
        return None
    return response.json()


def push_counters(post_id: int, counters: dict) -> None:
    try:
        httpx.put(f"{CONTENT_URL}/internal/posts/{post_id}/counters",
                  json=counters, timeout=TIMEOUT).raise_for_status()
    except httpx.HTTPError as e:
        log.warning("could not push counters for post %s: %s", post_id, e)


def notify(user_ids: list[int], type_: str, text: str, **extra) -> None:
    if not user_ids:
        return
    try:
        httpx.post(f"{NOTIFICATIONS_URL}/internal/notify",
                   json={"user_ids": user_ids, "type": type_, "text": text, **extra},
                   timeout=TIMEOUT).raise_for_status()
    except httpx.HTTPError as e:
        log.warning("could not send notification: %s", e)
