# SpotShare

Android app for sharing places ("spots") with photos, location and ratings, built for the
Mobile Device Programming course (CC3049, FCUP, 2026/2027).

The backend is made of five microservices (users, content, interactions, social and
notifications) written in Python with FastAPI. Each one has its own PostgreSQL database,
and they all run in Docker behind an nginx gateway.

## Structure

```
backend/   docker-compose.yml, nginx gateway, the 5 services, demo data script
android/   Android Studio project (Kotlin, Jetpack Compose, MVVM)
```

## Running the backend

Requires Docker Desktop.

```
cd backend
docker compose up --build -d
```

The gateway runs on http://localhost:8080. Each service has its API docs (Swagger)
at http://localhost:8001/docs to http://localhost:8005/docs.

Optional demo data (4 users, password `demo123`):

```
pip install httpx pillow
python seed_demo.py
```

## Running the app

1. Open the `android` folder in Android Studio.
2. Set the Gradle JDK to 17 (Settings > Build, Execution, Deployment > Build Tools > Gradle).
3. Run it on an emulator. The app connects to `http://10.0.2.2:8080/`, which is the host
   computer as seen from the emulator. For a real phone, change `API_BASE_URL` in
   `app/build.gradle.kts` to the computer's IP address.
