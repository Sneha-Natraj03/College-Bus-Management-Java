# College Bus Management — Java Backend

This package replaces the supplied Flask/Python backend with Java Spring Boot while keeping the original HTML/CSS/JavaScript frontend and its API URL paths.

## Technology
- Java 17
- Spring Boot 3.4.5
- Maven
- Spring Web
- Spring Data MongoDB
- Existing MongoDB database/collections: `users`, `buses`, `trip_updates`, `notifications`, `admin_events`

## Features carried over from the supplied Python backend
- Student and driver registration
- Admin/student/driver login and role checks
- Student dashboard, boarding point selection and boarding confirmation
- Student notifications and mark-as-read
- Driver dashboard, on-time/delayed updates and journey-start notifications
- Admin overview, add bus, assign bus to student, assign bus/route to driver
- Existing map stops and college location payload

## Requirements
1. Install JDK 17 or newer.
2. Install Maven 3.9+ and add its `bin` directory to Windows PATH.
3. Run MongoDB locally or create a MongoDB Atlas database.

## Configure database
Copy `.env.example` to `.env` for reference, then set environment variables in your terminal. Spring reads `MONGODB_URI`, `MONGODB_DATABASE`, `PORT`, `ADMIN_EMAIL`, and `ADMIN_PASSWORD` from the process environment. `.env` is not automatically loaded by Spring Boot.

PowerShell example:
```powershell
$env:MONGODB_URI="mongodb://localhost:27017/college_bus_management"
$env:MONGODB_DATABASE="college_bus_management"
$env:ADMIN_EMAIL="admin@college.com"
$env:ADMIN_PASSWORD="change-this-password"
```

## Run in VS Code / PowerShell
Open this folder in VS Code, open Terminal in the project root (the folder containing `pom.xml`), and run:
```powershell
mvn clean spring-boot:run
```
Open `http://localhost:5000` in your browser.

To create a runnable JAR:
```powershell
mvn clean package
java -jar target/college-bus-management-1.0.0.jar
```

## Default admin
If no admin environment variables are set, the application seeds `admin@college.com` with password `admin123` only when that email does not already exist. Change this for any real deployment.

## Important notes
- The Java backend uses the same SHA-256(salt + password), Base64 password format as the supplied Python backend, so existing password hashes in the same MongoDB database can be checked by the Java login endpoint.
- Session tokens are held in application memory, like the supplied Flask version. Restarting the server logs users out.
- The frontend files are copied unchanged. The backend keeps the original API routes and JSON keys.
- The supplied project describes its pickup point coordinates as demonstration coordinates. Confirm them with the college before real-world use.
- This is not live GPS tracking; the original project only displays route/stop locations and driver status updates.
- The OOP examples in `model/` demonstrate abstraction, encapsulation, inheritance, constructors, objects and polymorphism. The REST controller continues to use MongoDB documents to preserve the original document schema.
