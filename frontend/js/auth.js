"use strict";

const API_BASE_URL = "https://lc-datasentry-ai-api.onrender.com";

const loginForm = document.getElementById("loginForm");
const registerForm = document.getElementById("registerForm");
const loginTab = document.getElementById("loginTab");
const registerTab = document.getElementById("registerTab");
const formTitle = document.getElementById("formTitle");
const formDescription = document.getElementById("formDescription");
const message = document.getElementById("message");

function showMessage(text, type = "info") {
    message.textContent = text;
    message.className = "message visible " + type;
}

function clearMessage() {
    message.textContent = "";
    message.className = "message";
}

function showLogin() {
    clearMessage();
    loginForm.style.display = "block";
    registerForm.style.display = "none";
    registerForm.classList.add("hidden");

    loginTab.classList.add("active");
    registerTab.classList.remove("active");

    formTitle.textContent = "Welcome back";
    formDescription.textContent =
        "Sign in to access your data intelligence dashboard.";
}

function showRegister() {
    clearMessage();
    loginForm.style.display = "none";
    registerForm.classList.remove("hidden");
    registerForm.style.display = "block";

    registerTab.classList.add("active");
    loginTab.classList.remove("active");

    formTitle.textContent = "Create your account";
    formDescription.textContent =
        "Register to start managing your data.";
}

loginTab.addEventListener("click", showLogin);
registerTab.addEventListener("click", showRegister);

// Show or hide password fields.
document.querySelectorAll(".show-password").forEach(button => {
    button.addEventListener("click", () => {
        const field = document.getElementById(button.dataset.target);
        if (!field) return;

        const showing = field.type === "password";
        field.type = showing ? "text" : "password";
        button.textContent = showing ? "Hide" : "Show";
    });
});

// Safely read API responses.
async function readApiResponse(response) {
    const text = await response.text();

    let data = {};
    try {
        data = text ? JSON.parse(text) : {};
    } catch {
        data = { message: text };
    }

    if (!response.ok) {
        throw new Error(
            data.message || data.error || "Request failed (" + response.status + ")."
        );
    }

    return data;
}

// LOGIN
loginForm.addEventListener("submit", async event => {
    event.preventDefault();
    clearMessage();

    const email = document.getElementById("loginEmail").value.trim();
    const password = document.getElementById("loginPassword").value;
    const submitButton = loginForm.querySelector('[type="submit"]');

    submitButton.disabled = true;
    submitButton.textContent = "Signing in...";

    try {
        const response = await fetch(API_BASE_URL + "/api/auth/login", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ email, password })
        });

        const data = await readApiResponse(response);
        const result = data.data || data;

        const token =
            result.token ||
            result.accessToken ||
            result.jwt ||
            result.access_token;

        if (!token) {
            throw new Error("Login succeeded but no authentication token was returned. Check the API response.");
        }

        const user = result.user || result;

        sessionStorage.setItem("token", token);
        sessionStorage.setItem("authToken", token);
        sessionStorage.setItem("datasentry_token", token);
        sessionStorage.setItem("user", JSON.stringify(user));

        showMessage("Login successful. Opening dashboard...", "success");

        window.location.href = "index.html";

    } catch (error) {
        showMessage(error.message || "Unable to sign in.", "error");
    } finally {
        submitButton.disabled = false;
        submitButton.innerHTML = 'Sign In <span>→</span>';
    }
});

// REGISTRATION
registerForm.addEventListener("submit", async event => {
    event.preventDefault();
    clearMessage();

    const fullName = document.getElementById("registerName").value.trim();
    const email = document.getElementById("registerEmail").value.trim();
    const password = document.getElementById("registerPassword").value;
    const confirmPassword = document.getElementById("confirmPassword").value;
    const submitButton = registerForm.querySelector('[type="submit"]');

    if (password !== confirmPassword) {
        showMessage("Passwords do not match.", "error");
        return;
    }

    if (password.length < 8) {
        showMessage("Password must contain at least 8 characters.", "error");
        return;
    }

    submitButton.disabled = true;
    submitButton.textContent = "Creating account...";

    try {
        const response = await fetch(API_BASE_URL + "/api/auth/register", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ fullName, email, password })
        });

        await readApiResponse(response);

        registerForm.reset();
        document.getElementById("loginEmail").value = email;

        showLogin();
        showMessage("Account created successfully. You can now sign in.", "success");

    } catch (error) {
        showMessage(error.message || "Unable to create account.", "error");
    } finally {
        submitButton.disabled = false;
        submitButton.innerHTML = 'Create Account <span>→</span>';
    }
});

showLogin();