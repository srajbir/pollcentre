# 🗳️ PollCentre

PollCentre is a full-stack polling and voting application with an Android frontend and a Java Servlet backend.

---

## 📱 Frontend (Android)

### Features:
- User login and registration (Admin & Voter)
- View available polls
- Cast votes securely
- View poll results in real-time
- Material Design UI for smooth user experience

### Setup:
1. Open the `frontend/` folder in **Android Studio**.
2. Connect your emulator or Android device.
3. Make sure the backend API URL is correct (e.g. `http://<server-ip>:8080/pollcentre/`).
4. Click **Run ▶️** to build and install the app.

---

## ☕ Backend (Java Servlets + MySQL)

### Features:
- User authentication and session management
- Admin panel for creating, editing, and deleting polls
- Manage poll options and timing (start/end)
- Automatically update poll status based on end time
- Store and count votes in MySQL database
- REST-style API endpoints for frontend integration

### Setup:
1. Open the `backend/` folder in **Eclipse** or **IntelliJ IDEA**.
2. Configure a **MySQL** database using `pollcentredb.sql` and update credentials in `DBConnection.java`.
3. Deploy the project to **Apache Tomcat** (e.g., `http://localhost:8080/pollcentre/`).
4. Test API endpoints using browser or Postman.

---


## 📦 Project Structure
```
PollCentre/
│
├── frontend/     # Android app code
└── backend/      # Java Servlets + MySQL backend
```

---

Enjoy Learning!
