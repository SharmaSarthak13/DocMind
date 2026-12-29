# DocMind

**A secure document management REST API built with Spring Boot and PostgreSQL.**

DocMind is a backend application that allows users to register, authenticate, upload documents, retrieve their uploaded documents, and delete them securely.

The application uses JWT-based authentication, role-based security authorities, user-level document ownership, and persistent file storage.

## Features

- User registration and login
- Password hashing using BCrypt
- JWT-based stateless authentication
- Secure document uploads
- PDF, TXT, and DOCX file validation
- User-specific document listing
- Ownership-based document deletion
- PostgreSQL database integration
- Local file-system storage
- Structured JSON error responses
- Automated integration tests

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 21 (Maven compiler target) | Backend development |
| Spring Boot 4.0.9 | Application framework |
| Spring Security | Authentication and authorization |
| JWT (JJWT) | Token-based authentication |
| Spring Data JPA / Hibernate | Database operations |
| PostgreSQL 16 | Relational database |
| Maven | Build and dependency management |
| JUnit 5 and MockMvc | Automated testing |
| H2 Database | Isolated test database |

## Architecture

The application follows a layered architecture:

- **Controller:** Handles HTTP requests and responses.
- **Service:** Contains business logic and document operations.
- **Repository:** Performs database operations.
- **Entity:** Represents database models.
- **DTO:** Controls API request and response structures.
- **Security:** Handles JWT authentication and access control.
- **Exception:** Provides centralized error handling.

## API Endpoints

| Method | Endpoint | Description | Authentication |
|---|---|---|---|
| POST | `/api/auth/register` | Register a new user | No |
| POST | `/api/auth/login` | Authenticate and obtain JWT | No |
| GET | `/hello` | Health-check endpoint | No |
| POST | `/api/documents/upload` | Upload a document | Yes |
| GET | `/api/documents` | List authenticated user's documents | Yes |
| DELETE | `/api/documents/{id}` | Delete an owned document | Yes |

### Authentication

Protected endpoints require a JWT in the Authorization header:

`Authorization: Bearer <your-jwt-token>`

## Supported File Types

| File type | Validation |
|---|---|
| PDF | PDF file signature |
| TXT | Non-empty content and UTF-8 validation |
| DOCX | ZIP structure and required document entries |

Maximum upload size: **10 MB**.

## Getting Started

### Prerequisites

- JDK 25 runtime (or compatible Java 21+ environment)
- PostgreSQL 16
- Git

### 1. Clone the repository

```bash
git clone https://github.com/SharmaSarthak13/DocMind.git
cd DocMind
```

### 2. Create the PostgreSQL database

Create a database named:

```sql
CREATE DATABASE docmind;
```

### 3. Configure environment variables

Configure the following variables in your environment:

```text
DB_URL=jdbc:postgresql://localhost:5432/docmind
DB_USERNAME=your_postgresql_username
DB_PASSWORD=your_postgresql_password
JWT_SECRET=your_base64_encoded_jwt_secret
```

Use a strong, randomly generated Base64-encoded JWT secret suitable for your configured signing algorithm.

Never commit actual credentials or secrets to GitHub.

### 4. Run the application

On Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

On Linux/macOS:

```bash
./mvnw spring-boot:run
```

The application runs at:

`http://localhost:8080`

### 5. Run automated tests

Windows:

```powershell
.\mvnw.cmd clean test
```

Linux/macOS:

```bash
./mvnw clean test
```

## File Storage

Uploaded documents are stored locally in the configured storage directory.

Default directory:

```text
uploads/
```

The database stores document metadata and file-storage paths.

The `uploads/` directory is excluded from Git tracking.

## Security

- Passwords are hashed using BCrypt.
- JWT authentication is stateless.
- Protected API endpoints require authentication.
- Users can access and delete only their own documents.
- File paths are validated before deletion.
- Sensitive configuration is supplied through environment variables.

## Testing

The project includes automated tests covering:

- Application context loading
- User registration and login
- Duplicate registration
- Invalid credentials
- Input validation
- Document upload and file validation
- User-specific document listing
- Document deletion
- Document ownership isolation
- Physical file cleanup

**Latest reported test result: 12 tests passed.**

## Current Project Status

**DocMind V1 — Backend implementation complete.**

The current version focuses on secure document management through REST APIs.

Future development possibilities:

- React frontend
- Document text extraction
- AI-powered document question answering
- Retrieval-Augmented Generation (RAG)
- Vector database integration

## Author

**Sarthak Sharma**

GitHub: [SharmaSarthak13](https://github.com/SharmaSarthak13)