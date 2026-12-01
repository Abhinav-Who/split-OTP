export async function api(path, {method = "GET", data} = {}) {
    const headers = {};
    if (method === "POST") {
        const csrf = await api("/api/auth/csrf");
        headers[csrf.headerName] = csrf.token;
    }
    if (data !== undefined) headers["Content-Type"] = "application/json";

    let response;
    try {
        response = await fetch(path, {
            method, headers, body: data === undefined ? undefined : JSON.stringify(data),
            credentials: "same-origin", cache: "no-store"
        });
    } catch {
        throw new Error("Could not reach the site. Check your connection and try again.");
    }
    if (response.status === 204) return undefined;
    const result = response.headers.get("Content-Type")?.includes("application/json")
        ? await response.json() : {};
    if (!response.ok) {
        const error = new Error(result.message || "The request could not be completed. Try again.");
        error.code = result.code;
        error.status = response.status;
        error.retryAfter = Number(response.headers.get("Retry-After")) || 0;
        throw error;
    }
    return result;
}

export function showMessage(message = "") {
    const feedback = document.querySelector("#message");
    feedback.textContent = message;
    feedback.hidden = !message;
}
