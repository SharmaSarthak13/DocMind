
const API_BASE_URL =
    import.meta.env.VITE_API_BASE_URL || "http://localhost:8080";

// Read an error message returned by Spring Boot.
async function getErrorMessage(response) {
    try {
        const data = await response.json();
        return data.message || data.error || `Request failed (${response.status})`;
    } catch {
        return `Request failed (${response.status})`;
    }
}

// Common function for communicating with the backend.
async function apiRequest(endpoint, options = {}, token = null) {
    const headers = {
        ...options.headers,
    };

    if (token) {
        headers.Authorization = `Bearer ${token}`;
    }

    const response = await fetch(`${API_BASE_URL}${endpoint}`, {
        ...options,
        headers,
    });

    if (!response.ok) {
        if (response.status === 401 && token) {
            window.dispatchEvent(
                new Event("docmind:unauthorized")
            );
        }

        throw new Error(await getErrorMessage(response));
    }

    // DELETE returns HTTP 204 with no response body.
    if (response.status === 204) {
        return null;
    }

    return response.json();
}

// Register a new user.
export function registerUser(name, email, password) {
    return apiRequest("/api/auth/register", {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
        },
        body: JSON.stringify({ name, email, password }),
    });
}

// Login and receive a JWT token.
export function loginUser(email, password) {
    return apiRequest("/api/auth/login", {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
        },
        body: JSON.stringify({ email, password }),
    });
}

// Retrieve documents belonging to the authenticated user.
export function getDocuments(token) {
    return apiRequest("/api/documents", {}, token);
}

// Upload a document.
export function uploadDocument(file, token) {
    const formData = new FormData();
    formData.append("file", file);

    return apiRequest(
        "/api/documents/upload",
        {
            method: "POST",
            body: formData,
        },
        token
    );
}

// Delete a document by its database ID.
export function deleteDocument(id, token) {
    return apiRequest(
        `/api/documents/${id}`,
        {
            method: "DELETE",
        },
        token
    );
}


// Download a document using the authenticated user's JWT.

// Download a document using the authenticated user's JWT.
export async function downloadDocument(id, token) {
    const response = await fetch(
        `${API_BASE_URL}/api/documents/${id}/download`,
        {
            method: "GET",
            headers: {
                Authorization: `Bearer ${token}`,
            },
        }
    );

    if (!response.ok) {
        if (response.status === 401) {
            window.dispatchEvent(
                new Event("docmind:unauthorized")
            );
        }

        throw new Error(await getErrorMessage(response));
    }

    const blob = await response.blob();
    const disposition = response.headers.get("Content-Disposition");

    let fileName = `document-${id}`;

    if (disposition) {
        // Prefer RFC 5987 UTF-8 filename.
        const utf8Match = disposition.match(/filename\*=UTF-8''([^;]+)/i);

        // Fallback to regular filename.
        const regularMatch = disposition.match(/filename="?([^";]+)"?/i);

        if (utf8Match) {
            try {
                fileName = decodeURIComponent(utf8Match[1]);
            } catch {
                fileName = utf8Match[1];
            }
        } else if (regularMatch) {
            fileName = regularMatch[1];
        }
    }

    const downloadUrl = window.URL.createObjectURL(blob);
    const link = document.createElement("a");

    link.href = downloadUrl;
    link.download = fileName;

    document.body.appendChild(link);
    link.click();
    link.remove();

    // Release the object URL after the browser has started downloading.
    setTimeout(() => window.URL.revokeObjectURL(downloadUrl), 1000);
}


// Fetch a PDF for in-app preview using authenticated access.
export async function previewDocument(id, token) {
    const response = await fetch(
        `${API_BASE_URL}/api/documents/${id}/download`,
        {
            method: "GET",
            headers: {
                Authorization: `Bearer ${token}`,
            },
        }
    );

    if (!response.ok) {
        if (response.status === 401) {
            window.dispatchEvent(
                new Event("docmind:unauthorized")
            );
        }

        throw new Error(await getErrorMessage(response));
    }

    const blob = await response.blob();

    if (blob.type && blob.type !== "application/pdf") {
        throw new Error("This document is not a PDF.");
    }

    return blob;
}
