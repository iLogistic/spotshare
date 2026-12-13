import io
import random
import sys
import unicodedata

import httpx
from PIL import Image, ImageDraw

BASE = sys.argv[1].rstrip("/") if len(sys.argv) > 1 else "http://localhost:8080"
PASSWORD = "demo123"

USERS = [
    ("ana", "Coffee hunter. Always looking for the next pastel de nata.", ["food", "culture"]),
    ("rui", "Street photographer around Lisbon and Porto.", ["urban", "nightlife"]),
    ("marta", "Weekend hikes and surf in Peniche.", ["nature", "sports"]),
    ("demo", "Demo account for the presentation.", ["food", "nature"]),
]

SPOTS = [
    ("ana", "food", "Best pastel de nata in Belém", "Still warm at 9am, no queue on weekdays.", 38.6975, -9.2032, ("#f6d365", "#fda085")),
    ("ana", "culture", "Tile museum cloister", "Quiet courtyard, free on Sunday mornings.", 38.7247, -9.1136, ("#89f7fe", "#66a6ff")),
    ("rui", "urban", "Tram 28 at golden hour", "Wait at the Graça stop for the best light.", 38.7166, -9.1307, ("#fbc2eb", "#a6c1ee")),
    ("rui", "nightlife", "Rooftop in Bairro Alto", "Cheap drinks, view of the river, gets busy after 11.", 38.7128, -9.1452, ("#2c3e50", "#fd746c")),
    ("marta", "nature", "Sunset at Cabo da Roca", "Westernmost point of Europe. Bring a jacket.", 38.7804, -9.4989, ("#ff9a9e", "#fad0c4")),
    ("marta", "sports", "Surf lesson in Peniche", "Supertubos beach, good for beginners in the morning.", 39.3456, -9.3626, ("#43cea2", "#185a9d")),
    ("ana", "food", "Hidden tasca in Alfama", "Grilled sardines, house wine, cash only.", 38.7118, -9.1300, ("#f093fb", "#f5576c")),
    ("marta", "nature", "Sintra forest trail", "Two hours loop through the moss forest.", 38.7876, -9.3906, ("#56ab2f", "#a8e063")),
]


def photo(title: str, colours: tuple[str, str]) -> bytes:
    w, h = 1200, 900
    top, bottom = (Image.new("RGB", (1, 1), c).getpixel((0, 0)) for c in colours)
    img = Image.new("RGB", (w, h))
    draw = ImageDraw.Draw(img)
    for y in range(h):
        t = y / h
        draw.line([(0, y), (w, y)], fill=tuple(int(a + (b - a) * t) for a, b in zip(top, bottom)))
    ascii_title = unicodedata.normalize("NFKD", title).encode("ascii", "ignore").decode()
    draw.text((40, h - 80), ascii_title, fill="white", font_size=48)
    out = io.BytesIO()
    img.save(out, "JPEG", quality=85)
    return out.getvalue()


def main() -> None:
    http = httpx.Client(base_url=BASE, timeout=30)
    tokens, ids = {}, {}
    for username, description, interests in USERS:
        r = http.post("/auth/register", json={"username": username, "password": PASSWORD,
                                               "description": description, "interests": interests})
        if r.status_code == 409:
            r = http.post("/auth/login", json={"username": username, "password": PASSWORD})
        r.raise_for_status()
        tokens[username] = {"Authorization": f"Bearer {r.json()['token']}"}
        ids[username] = r.json()["user"]["id"]
    print("users:", ", ".join(ids))

    for a, b in [("demo", "ana"), ("demo", "marta"), ("ana", "rui"), ("rui", "marta"), ("marta", "ana"), ("ana", "demo")]:
        http.post(f"/social/follow/{ids[b]}", headers=tokens[a]).raise_for_status()

    post_ids = []
    for author, category, title, body, lat, lng, colours in SPOTS:
        r = http.post("/posts", headers=tokens[author],
                      data={"type": "photo", "category": category, "title": title, "body": body,
                            "source": "camera", "latitude": lat, "longitude": lng,
                            "device_tilt": random.randint(60, 95)},
                      files={"image": ("photo.jpg", photo(title, colours), "image/jpeg")})
        r.raise_for_status()
        post_ids.append(r.json()["id"])
    r = http.post("/posts", headers=tokens["rui"], data={"type": "note", "category": "urban", "source": "text",
                  "title": "Tip: Lisbon card", "body": "Worth it if you visit 3+ museums in a day. Includes all public transport."})
    r.raise_for_status()
    post_ids.append(r.json()["id"])
    print("spots:", len(post_ids))

    rng = random.Random(7)
    comments = ["Going there this weekend!", "Totally agree", "Thanks for the tip", "Love this place", "Is it busy on Saturdays?"]
    for pid in post_ids:
        for username in USERS:
            u = username[0]
            if rng.random() < 0.85:
                http.post(f"/interactions/posts/{pid}/view", headers=tokens[u])
            if rng.random() < 0.6:
                http.put(f"/interactions/posts/{pid}/rating", headers=tokens[u], json={"stars": rng.choice([3, 4, 4, 5, 5])})
            if rng.random() < 0.6:
                http.put(f"/interactions/posts/{pid}/reaction", headers=tokens[u], json={"value": rng.choice([1, 1, 1, -1])})
            if rng.random() < 0.3:
                http.post(f"/interactions/posts/{pid}/comments", headers=tokens[u], json={"text": rng.choice(comments)})

    r = http.post("/social/lists", headers=tokens["demo"], json={"name": "Lisbon weekend"})
    r.raise_for_status()
    for pid in post_ids[:3]:
        http.post(f"/social/lists/{r.json()['id']}/items", headers=tokens["demo"], json={"post_id": pid})

    http.post("/social/share", headers=tokens["ana"],
              json={"post_id": post_ids[6], "to_user_ids": [ids["demo"]], "text": "You have to try this one"}).raise_for_status()
    http.post(f"/social/messages/{ids['demo']}", headers=tokens["ana"], json={"text": "Are you free on Saturday?"})
    print(f"done. Log in as demo / {PASSWORD}")


if __name__ == "__main__":
    main()
