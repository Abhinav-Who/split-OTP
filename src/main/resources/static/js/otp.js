import {api, showMessage} from "./api.js";

const registration = new URLSearchParams(location.search).get("flow") === "registration";
const endpoints = registration ? "/api/registration" : "/api/otp";
const verifyLabel = registration ? "Verify and create account" : "Verify and sign in";
const form = document.querySelector("#otp-form");
const verify = document.querySelector("#verify");
const resend = document.querySelector("#resend");
const expiry = document.querySelector("#expiry");
const inbox = document.querySelector("#demo-inbox");
const demoSms = document.querySelector("#demo-sms");
const demoEmail = document.querySelector("#demo-email");

const editContacts = document.querySelector("#edit-contacts");
const destinations = document.querySelector("#destinations");
verify.textContent = verifyLabel;
editContacts.hidden = !registration;

let challengeId;
let expiresAt = 0;
let resendAt = 0;
let busy = "";
let ready = false;

function secondsUntil(time) {
    return Math.max(0, Math.ceil((time - Date.now()) / 1000));
}

function update() {
    const seconds = secondsUntil(expiresAt);
    const cooldown = secondsUntil(resendAt);
    verify.disabled = !ready || Boolean(busy) || !challengeId || !seconds;
    editContacts.disabled = Boolean(busy);
    resend.disabled = !ready || Boolean(busy) || Boolean(cooldown);
    resend.textContent = busy === "resend" ? "Sending…" : cooldown ? `Resend in ${cooldown}s` : "Resend codes";
    if (!ready) return;
    expiry.textContent = seconds ? `Codes expire in ${seconds}s.`
        : "No active codes. Request another pair to continue.";
    if (!seconds) clearInbox();
}

function clearInbox() {
    inbox.hidden = true;
    inbox.open = false;
    demoSms.textContent = "";
    demoEmail.textContent = "";
}

async function loadChallenge(status) {
    ready = true;
    challengeId = status.challengeId;
    expiresAt = Date.now() + (status.expiresIn || 0) * 1000;
    const retryIn = status.resendIn ?? Math.max(0, (status.expiresIn || 0) - 90);
    resendAt = Math.max(resendAt, Date.now() + retryIn * 1000);
    destinations.hidden = !registration;
    if (registration) destinations.textContent = "SMS to " + status.phone + " and email to " + status.email + ".";
    clearInbox();
    update();
    if (!challengeId) return;

    const expectedId = challengeId;
    try {
        const demo = await api(endpoints + "/mock-inbox");
        if (expectedId !== challengeId || !secondsUntil(expiresAt)) return;
        demoSms.textContent = demo.mobileOtp;
        demoEmail.textContent = demo.emailOtp;
        inbox.hidden = false;
    } catch {
        // The inbox is available only in mock mode and only for the current challenge.
    }
}

function handleError(error) {
    if (error.status === 401) {
        location.replace(registration ? "/register.html" : "/");
        return;
    }
    if (registration && error.code === "USERNAME_UNAVAILABLE") {
        location.replace("/register.html?username=unavailable");
        return;
    }
    if (error.retryAfter) resendAt = Date.now() + error.retryAfter * 1000;
    if ([409, 410, 503].includes(error.status)) {
        challengeId = undefined;
        expiresAt = 0;
        form.reset();
    }
    showMessage(error.message);
}

form.addEventListener("submit", async event => {
    event.preventDefault();
    if (verify.disabled) return;
    busy = "verify";
    showMessage();
    update();
    verify.textContent = "Verifying…";
    try {
        const data = {...Object.fromEntries(new FormData(form)), challengeId};
        await api(endpoints + "/verify", {method: "POST", data});
        form.reset();
        location.replace(registration ? "/?registered=1" : "/dashboard.html");
    } catch (error) {
        handleError(error);
    } finally {
        busy = "";
        verify.textContent = verifyLabel;
        update();
    }
});

resend.addEventListener("click", async () => {
    if (resend.disabled) return;
    busy = "resend";
    showMessage();
    update();
    try {
        const status = await api(endpoints + "/resend", {method: "POST"});
        form.reset();
        await loadChallenge(status);
    } catch (error) {
        handleError(error);
    } finally {
        busy = "";
        update();
    }
});

editContacts.addEventListener("click", async () => {
    busy = "edit";
    update();
    try {
        await api(endpoints + "/cancel", {method: "POST"});
        location.replace("/register.html");
    } catch (error) {
        handleError(error);
        busy = "";
        update();
    }
});

async function init() {
    try {
        const status = await api(registration ? endpoints + "/status" : "/api/auth/status");
        if (status.status === "ANONYMOUS") return location.replace(registration ? "/register.html" : "/");
        if (status.status === "AUTHENTICATED") return location.replace("/dashboard.html");
        await loadChallenge(status);
        if (registration && new URLSearchParams(location.search).has("delivery")) {
            showMessage("We could not send both codes. Try resending after the cooldown.");
        }
        setInterval(update, 250);
    } catch (error) {
        expiry.textContent = "";
        showMessage(error.message);
    }
}

init();
