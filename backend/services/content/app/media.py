import os
import re
from pathlib import Path
from uuid import uuid4

from fastapi import HTTPException, UploadFile
from PIL import Image, ImageOps

MEDIA_DIR = Path(os.environ.get("MEDIA_DIR", "./media"))
MEDIA_DIR.mkdir(parents=True, exist_ok=True)

FULL_SIZE = 1600
THUMB_SIZE = 400

VALID_NAME = re.compile(r"^[a-f0-9]{32}(_thumb)?\.jpg$")


def save_image(upload: UploadFile) -> tuple[str, str]:
    try:
        image = Image.open(upload.file)
        image = ImageOps.exif_transpose(image).convert("RGB")
    except Exception:
        raise HTTPException(status_code=400, detail="The file is not a valid image")

    name = uuid4().hex
    full_name, thumb_name = f"{name}.jpg", f"{name}_thumb.jpg"

    full = image.copy()
    full.thumbnail((FULL_SIZE, FULL_SIZE))
    full.save(MEDIA_DIR / full_name, "JPEG", quality=85)

    image.thumbnail((THUMB_SIZE, THUMB_SIZE))
    image.save(MEDIA_DIR / thumb_name, "JPEG", quality=70)
    return full_name, thumb_name


def media_path(name: str) -> Path | None:
    if not VALID_NAME.match(name):
        return None
    path = MEDIA_DIR / name
    return path if path.exists() else None


def delete_files(*names: str | None) -> None:
    for name in names:
        if name and VALID_NAME.match(name):
            (MEDIA_DIR / name).unlink(missing_ok=True)
