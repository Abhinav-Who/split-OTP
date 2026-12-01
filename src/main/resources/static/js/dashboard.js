import {api, showMessage} from "./api.js";

const logout = document.querySelector("#logout");
const welcome = document.querySelector("#welcome");

async function load() {
    try {
        const {username} = await api("/api/dashboard");
        welcome.textContent = `Signed in as ${username}.`;
        logout.disabled = false;
    } catch (error) {
        if (error.status === 401) return location.replace("/");
        welcome.textContent = "";
        showMessage(error.message);
    }
}

logout.addEventListener("click", async () => {
    logout.disabled = true;
    try {
        await api("/api/auth/logout", {method: "POST"});
        location.replace("/");
    } catch (error) {
        showMessage(error.message);
        logout.disabled = false;
    }
});

load();
