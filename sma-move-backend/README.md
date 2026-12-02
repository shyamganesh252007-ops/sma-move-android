# SMA-Move Backend (PHP & MariaDB)

This directory contains the secure RESTful API backend for the SMA-Move Android application.

## 🚀 Overview

The SMA-Move backend is written in pure PHP 8+ and connects to a MariaDB database. It handles user authentication (JWT), secure medical document storage, and clinical tracking (MoveTrack data). It is designed to run on a standard XAMPP stack or any modern LEMP/LAMP environment.

## 📋 Requirements

* PHP 8.1 or higher (with PDO, mbstring, and openssl extensions)
* MariaDB 10.4+ or MySQL 8.0+
* Composer (optional, for dependencies if added later)
* XAMPP (recommended for local development)

## 🛠️ Setup Instructions

### 1. Database Creation
1. Start MySQL/MariaDB in XAMPP.
2. Open phpMyAdmin (usually `http://localhost/phpmyadmin`).
3. Create a new database named `sma_move`.
4. Import the SQL migration files located in `database/` to set up the required tables.

### 2. Environment Configuration
1. Copy the example configuration file:
   ```bash
   cp .env.example .env
   ```
2. Open `.env` and fill in your secure local credentials. **Never commit `.env` to version control.**
   * Configure `DB_HOST`, `DB_NAME`, `DB_USER`, and `DB_PASS`.
   * Set a strong, randomly generated `JWT_SECRET`.

### 3. Running the Server (XAMPP)
If you are using XAMPP:
1. Ensure this folder (`sma-move-backend`) is located inside your `C:\xampp\htdocs\` directory (or symbolically linked).
2. Start the Apache server from the XAMPP Control Panel.
3. The API will be accessible at: `http://localhost/sma-move-backend/api/` (or your configured virtual host).

### 4. Android Client Configuration
To connect the Android app to this backend:
1. Open the Android project in Android Studio.
2. Locate the network configuration (`ApiConfig.kt` or `local.properties`).
3. Set the base URL to your local server (e.g., `http://10.0.2.2/sma-move-backend/api/` for Android Emulator).

## 🔒 Security Notes
* **Data Privacy:** This system handles sensitive health information. Ensure all endpoints are protected via the JWT middleware.
* **Uploads:** Document uploads are stored in the `uploads/` directory. This directory is ignored by Git to prevent accidental leakage of patient data. Ensure directory permissions are correctly restricted in production.
* **Credentials:** Never hardcode credentials in PHP files. Always use the `.env` configuration file.
