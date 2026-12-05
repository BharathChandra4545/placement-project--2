function readCookie(name) {
    const prefix = `${name}=`;
    const cookie = document.cookie.split("; ").find((item) => item.startsWith(prefix));
    return cookie ? decodeURIComponent(cookie.slice(prefix.length)) : null;
}

function showMessage(message, isError) {
    const container = document.getElementById("formMessage");
    container.textContent = message;
    container.classList.toggle("error", isError);
    container.hidden = false;
}

async function submitAuthForm(form, endpoint, payload, successMessage) {
    const button = form.querySelector("button[type='submit']");
    button.disabled = true;

    try {
        const csrfToken = readCookie("XSRF-TOKEN");
        if (!csrfToken) {
            throw new Error("Security token is missing. Refresh the page and try again.");
        }

        const response = await fetch(endpoint, {
            method: "POST",
            credentials: "same-origin",
            headers: {
                "Content-Type": "application/json",
                "X-XSRF-TOKEN": csrfToken
            },
            body: JSON.stringify(payload)
        });
        const result = response.status === 204 ? null : await response.json();

        if (!response.ok) {
            throw new Error(result?.message || "We couldn't complete your request. Please try again.");
        }

        showMessage(successMessage(result), false);
        if (form.id === "registerForm") {
            window.location.assign("/login.html?registered=1");
        } else {
            window.location.assign("/dashboard.html");
        }
    } catch (error) {
        showMessage(error.message || "A network error occurred. Please try again.", true);
    } finally {
        button.disabled = false;
    }
}

const loginForm = document.getElementById("loginForm");
if (loginForm && new URLSearchParams(window.location.search).has("registered")) {
    showMessage("Your account is ready. Sign in to continue.", false);
}
if (loginForm) {
    loginForm.addEventListener("submit", (event) => {
        event.preventDefault();
        if (!loginForm.reportValidity()) {
            return;
        }
        submitAuthForm(
            loginForm,
            "/api/auth/login",
            {
                email: loginForm.email.value.trim(),
                password: loginForm.password.value
            },
            (user) => `Signed in successfully. Welcome, ${user.fullName}. Your session is active.`
        );
    });
}

const registerForm = document.getElementById("registerForm");
if (registerForm) {
    registerForm.addEventListener("submit", (event) => {
        event.preventDefault();
        if (!registerForm.reportValidity()) {
            return;
        }
        if (registerForm.password.value !== registerForm.confirmPassword.value) {
            showMessage("Password and confirmation do not match.", true);
            registerForm.confirmPassword.focus();
            return;
        }
        submitAuthForm(
            registerForm,
            "/api/auth/register",
            {
                fullName: registerForm.fullName.value.trim(),
                email: registerForm.email.value.trim(),
                password: registerForm.password.value,
                confirmPassword: registerForm.confirmPassword.value
            },
            (user) => `Account created for ${user.email}. You can now sign in.`
        );
    });
}
