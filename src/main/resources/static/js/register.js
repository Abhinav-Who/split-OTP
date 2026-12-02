import {api, showMessage} from "./api.js";

const form = document.querySelector("#registration");
const confirmation = document.querySelector("#confirmation");
const send = document.querySelector("#send");
const edit = document.querySelector("#edit");
const resume = document.querySelector("#resume");

function showForm() {
    confirmation.hidden = true;
    form.hidden = false;
    document.querySelector("#email").focus();
}

form.addEventListener("submit", event => {
    event.preventDefault();
    showMessage();
    const phone = form.elements.phone.value.trim().replace(/[ ().-]/g, "");
    if (!/^\+[1-9][0-9]{7,14}$/.test(phone)) {
        showMessage("Enter a phone number starting with + and its country calling code.");
        form.elements.phone.focus();
        return;
    }
    if (new TextEncoder().encode(form.elements.password.value).length > 72) {
        showMessage("Choose a password of at most 72 UTF-8 bytes.");
        form.elements.password.focus();
        return;
    }
    document.querySelector("#confirm-phone").textContent = phone;
    document.querySelector("#confirm-email").textContent = form.elements.email.value.trim();
    form.hidden = true;
    confirmation.hidden = false;
    send.focus();
});

edit.addEventListener("click", showForm);
send.addEventListener("click", async () => {
    const data = Object.fromEntries(new FormData(form));
    send.disabled = true;
    edit.disabled = true;
    showMessage();
    try {
        await api("/api/registration/start", {method: "POST", data});
        location.assign(resume.href);
    } catch (error) {
        if (error.code === "DELIVERY_FAILED") {
            location.assign(resume.href + "&delivery=failed");
            return;
        }
        const retry = error.retryAfter ? " Try again in " + error.retryAfter + " seconds." : "";
        showMessage(error.message + retry);
    } finally {
        send.disabled = false;
        edit.disabled = false;
    }
});

if (new URLSearchParams(location.search).has("username")) {
    showMessage("That username was taken during verification. Choose another username.");
}

api("/api/registration/status").then(status => {
    resume.hidden = status.status !== "REGISTRATION_PENDING";
}).catch(() => {});
