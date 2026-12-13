# SpotShare

Android app for sharing places ("spots") with photos, location and ratings, built for the
Mobile Device Programming course (CC3049, FCUP, 2026/2027).

The backend is made of five microservices (users, content, interactions, social and
notifications) written in Python with FastAPI. Each one has its own PostgreSQL database,
and they all run in Docker behind an nginx gateway.

## Structure

```
backend/
  docker-compose.yml   the 11 containers (gateway, 5 services, 5 databases)
  gateway/nginx.conf   routes each URL prefix to its service
  services/<name>/     one folder per service: Dockerfile, requirements.txt, app/
  seed_demo.py         fills the databases with demo data
android/               Android Studio project (Kotlin, Jetpack Compose, MVVM)
demo/spotshare-demo.mp4  demonstration video (zip only, not in the GitHub repository)
```

## 1. Starting the services

Requires Docker Desktop (running).

```
cd backend
docker compose up --build -d
```

The first run builds the five images and takes a few minutes. Each service waits until its
database is healthy, then creates its tables. To check that everything is up:

```
docker compose ps
```

All 11 containers should be `Up`, and the databases `(healthy)`.

| Address | What |
|---|---|
| http://localhost:8080 | gateway, the only address the app uses |
| http://localhost:8001/docs | users service (Swagger) |
| http://localhost:8002/docs | content service |
| http://localhost:8003/docs | interactions service |
| http://localhost:8004/docs | social service |
| http://localhost:8005/docs | notifications service |

## 2. Filling the databases with demo data

Run once, with the services running and the databases empty:

```
pip install httpx pillow
python seed_demo.py
```

It creates 4 users (`ana`, `rui`, `marta` and `demo`, all with the password `demo123`),
9 spots with photos and GPS coordinates, ratings, comments, likes, follows, a favourite
list and a conversation. Log in to the app as `demo` to see everything.

## 3. Other useful commands

Run from the `backend` folder.

| Command | What it does |
|---|---|
| `docker compose logs -f content` | follow the logs of one service |
| `docker compose stop interactions` | stop one service, to test graceful degradation |
| `docker compose start interactions` | start it again |
| `docker compose down` | stop everything, keeping the data |
| `docker compose down -v` | stop everything and delete all data (then run steps 1 and 2 again) |

## 4. Running the app

1. Open the `android` folder in Android Studio.
2. Set the Gradle JDK to 17 (Settings > Build, Execution, Deployment > Build Tools > Gradle > Gradle JDK).
3. Run it on an emulator (tested on a Pixel 7 with Android 14). The app connects to
   `http://10.0.2.2:8080/`, which is the host computer as seen from the emulator.
   For a real phone, change `API_BASE_URL` in `app/build.gradle.kts` to the computer's IP
   address on the local network.

Without logging in, the app works in visitor mode (trending feed, search, viewing spots).
