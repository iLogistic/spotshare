from datetime import datetime

from .models import Post, utcnow

SORTS = ("recent", "rating", "views", "interactions", "trending")


def weighted_rating(post: Post) -> float:
    prior_count, prior_value = 2, 3
    return (post.rating_sum + prior_count * prior_value) / (post.rating_count + prior_count)


def interactions(post: Post) -> int:
    return post.likes + post.dislikes + post.comments + post.rating_count


def trending_score(post: Post, now: datetime) -> float:
    engagement = (
        1
        + post.views * 0.2
        + post.likes * 2
        - post.dislikes
        + post.comments * 3
        + post.rating_sum * 0.8
    )
    age_hours = max((now - post.created_at).total_seconds() / 3600, 0)
    return max(engagement, 0.1) / (age_hours + 2) ** 1.2


def personal_score(post: Post, now: datetime, interests: set[str], following: set[int]) -> float:
    score = trending_score(post, now)
    if post.category in interests:
        score *= 2.5
    if post.author_id in following:
        score *= 3
    return score


def sort_posts(posts: list[Post], sort: str) -> list[Post]:
    now = utcnow()
    keys = {
        "recent": lambda p: p.created_at,
        "rating": weighted_rating,
        "views": lambda p: p.views,
        "interactions": interactions,
        "trending": lambda p: trending_score(p, now),
    }
    return sorted(posts, key=keys[sort], reverse=True)
