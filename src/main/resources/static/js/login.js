import {api, showMessage} from "./api.js";

const form = document.querySelector("#login-form");
const submit = form.querySelector("button");
const link = document.querySelector("#continue-link");

async function checkSession() {
    const {status} = await api("/api/auth/status");
    if (status === "AUTHENTICATED") location.replace("/dashboard.html");
    link.hidden = status !== "OTP_REQUIRED";
}

form.addEventListener("submit", async event => {
    event.preventDefault();
    if (submit.disabled) return;
    showMessage();
    submit.disabled = true;
    submit.textContent = "Signing in…";
    const credentials = Object.fromEntries(new FormData(form));
    try {
        await api("/api/auth/login", {method: "POST", data: credentials});
        form.reset();
        location.assign("/otp.html");
    } catch (error) {
        showMessage(error.message);
        await checkSession().catch(() => {});
    } finally {
        delete credentials.password;
        submit.disabled = false;
        submit.textContent = "Continue";
    }
});

checkSession().catch(error => showMessage(error.message));

if (new URLSearchParams(location.search).has("registered")) {
    document.querySelector(".intro").textContent = "Account created. Sign in with your new username and password.";
}
