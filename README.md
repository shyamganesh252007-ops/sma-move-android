# SMA-Move 

SMA-Move is a comprehensive mobile health application designed for Spinal Muscular Atrophy (SMA) patients, their caregivers, and medical professionals. This repository contains the complete SMA-Move system: a modern Android client application and its accompanying PHP REST API backend.

## 📱 Android Application

The Android client is built natively using Kotlin and Jetpack Compose. It features a modern, accessible UI that conforms to Material Design 3 guidelines.

**Key Features:**
* **Jetpack Compose UI:** Fully declarative UI for all screens (Authentication, Dashboard, Wellbeing Journal, MoveTrack, Medical Records).
* **Role-Based Access Control:** Distinct interfaces and permissions for Patients, Family/Caregivers, and Medical Professionals.
* **On-Device Machine Learning:** Implements Google MediaPipe for secure, offline pose estimation in the MoveTrack module.
* **Encrypted Storage:** Utilizes Jetpack Security (`EncryptedSharedPreferences`) for secure local token and credential management.
* **Accessibility-First:** Built-in high-contrast modes, dynamic text scaling, and optimized screen reader support (TalkBack).

**Tech Stack:** Kotlin, Jetpack Compose, Coroutines, Flow, Retrofit2, CameraX, MediaPipe, Jetpack Security.

### 🛠️ Android Setup
1. Open this repository root (`sma-move-android`) in **Android Studio**.
2. Sync the Gradle project to download required dependencies.
3. Configure the backend API URL (usually `http://10.0.2.2/sma-move-backend/api/` for emulator testing) in the networking configuration.
4. Build and run on an Android device or emulator running API 26+.

---

## ⚙️ PHP Backend

The backend is a secure RESTful API built in PHP 8+, utilizing a MariaDB database. It handles user authentication, clinical data synchronization, and medical document management.

**Key Features:**
* **RESTful Architecture:** Clear, structured endpoints for all client operations.
* **JWT Authentication:** Secure, stateless token-based authentication.
* **PDO MariaDB Connection:** Secure database interactions using native prepared statements to prevent SQL injection.
* **Document Management:** Secure endpoints for uploading and retrieving medical records (PDF/Images).

**Tech Stack:** PHP 8.1+, MariaDB/MySQL.

### 🛠️ Backend Setup
The backend source is located in the `sma-move-backend/` directory.

1. Install a local development server like **XAMPP** (Apache, MariaDB, PHP).
2. Copy the contents of the `sma-move-backend/` directory to your `htdocs` or `/var/www/html` folder (e.g., `C:\xampp\htdocs\sma-move-backend`).
3. Set up the MariaDB database using the provided SQL migration scripts in `sma-move-backend/database/`.
4. Copy `sma-move-backend/.env.example` to `sma-move-backend/.env` and configure your database credentials and `JWT_SECRET`.
5. Start Apache and MariaDB via the XAMPP Control Panel.

*For detailed backend instructions, see the [Backend README](sma-move-backend/README.md).*

---

## 📁 Repository Structure

```text
sma-move-android/
├── app/                  # Android application source (Kotlin, XML, Assets)
├── gradle/               # Gradle build system wrapper and properties
├── sma-move-backend/     # Complete PHP/MariaDB backend source
│   ├── api/              # API Endpoints (Auth, Journal, MoveTrack, etc.)
│   ├── config/           # Database and Environment configuration
│   ├── database/         # SQL schema and migration scripts
│   ├── ...               # Other backend directories (models, services, utils)
│   └── README.md         # Backend-specific documentation
├── build.gradle.kts      # Android project build configuration
└── README.md             # This file
```

## 🔒 Security

This project processes sensitive clinical and personal data.
* **Do not** commit `.env` files containing database credentials or JWT secrets.
* **Do not** commit real patient records, images, or tracking data.
* **Always** use HTTPS/TLS in production to secure API traffic.
