const csrfCookie = "XSRF-TOKEN";

function readCookie(name) {
    const prefix = `${name}=`;
    const item = document.cookie.split("; ").find((cookie) => cookie.startsWith(prefix));
    return item ? decodeURIComponent(item.slice(prefix.length)) : null;
}

function escapeHtml(value) {
    return String(value ?? "").replace(/[&<>"']/g, (character) => ({
        "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
    })[character]);
}

async function apiRequest(url, options = {}) {
    const request = { credentials: "same-origin", ...options, headers: { ...(options.headers || {}) } };
    if (request.method && request.method !== "GET") {
        let token = readCookie(csrfCookie);
        if (!token) {
            await fetch("/", { credentials: "same-origin" });
            token = readCookie(csrfCookie);
        }
        if (!token) {
            throw new Error("Security token is missing. Refresh the page and try again.");
        }
        request.headers["X-XSRF-TOKEN"] = token;
    }
    if (request.body && typeof request.body !== "string") {
        request.headers["Content-Type"] = "application/json";
        request.body = JSON.stringify(request.body);
    }
    const response = await fetch(url, request);
    if (response.status === 204) {
        return null;
    }
    const contentType = response.headers.get("content-type") || "";
    const result = contentType.includes("application/json") ? await response.json() : null;
    if (!response.ok) {
        if (response.status === 401 && document.body.dataset.page === "dashboard") {
            window.location.assign("/login.html");
        }
        const error = new Error(result?.message || "We couldn't complete your request. Please try again.");
        error.status = response.status;
        throw error;
    }
    return result;
}

function showNavigationStatus(navActions, message) {
    let status = navActions.querySelector("[data-nav-status]");
    if (!status) {
        status = document.createElement("span");
        status.className = "nav-user";
        status.dataset.navStatus = "";
        status.setAttribute("role", "status");
        navActions.prepend(status);
    }
    status.textContent = message;
}

async function setupPublicAuthNavigation() {
    const navActions = document.querySelector(".nav-actions");
    if (!navActions) return;

    let user;
    try {
        user = await apiRequest("/api/auth/me");
    } catch (error) {
        if (error.status === 401) return;
        showNavigationStatus(navActions, "Unable to verify sign-in status.");
        return;
    }

    navActions.innerHTML = `<span class="nav-user">${escapeHtml(user.fullName)}</span>
        <a class="button button-quiet" href="/dashboard.html">Dashboard</a>
        <button class="button button-primary" type="button" data-nav-logout>Logout</button>`;
    navActions.querySelector("[data-nav-logout]").addEventListener("click", async (event) => {
        const button = event.currentTarget;
        button.disabled = true;
        try {
            await apiRequest("/api/auth/logout", { method: "POST" });
            window.location.assign("/");
        } catch (error) {
            button.disabled = false;
            showNavigationStatus(navActions, error.message);
        }
    });
}

function showNotice(element, message, isError = false) {
    if (!element) return;
    element.textContent = message;
    element.classList.toggle("error", isError);
    element.hidden = false;
}

function labelLocationType(value) {
    const normalized = String(value || "").toUpperCase().replace(/[- ]/g, "_");
    if (normalized === "ON_SITE" || normalized === "ONSITE") return "On-site";
    if (normalized === "HYBRID") return "Hybrid";
    return "Remote";
}

function statusMarkup(status) {
    const value = String(status || "OPEN").toUpperCase();
    const label = value === "OPEN" ? "Active" : value.charAt(0) + value.slice(1).toLowerCase();
    return `<span class="status-pill ${escapeHtml(value.toLowerCase())}">${escapeHtml(label)}</span>`;
}

function formatDeadlineDate(dateValue) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(dateValue || "")) return escapeHtml(dateValue || "Not specified");
    const [year, month, day] = dateValue.split("-").map(Number);
    return new Intl.DateTimeFormat(undefined, {
        day: "numeric",
        month: "short",
        year: "numeric",
        timeZone: "UTC"
    }).format(new Date(Date.UTC(year, month - 1, day)));
}

function deadlineRemainingLabel(job) {
    if (job.status === "EXPIRED" || job.daysRemaining < 0) return "Expired";
    if (job.status === "CLOSED") return "Applications closed";
    if (job.daysRemaining === 0) return "Due today";
    if (job.daysRemaining === 1) return "1 day left";
    return `${job.daysRemaining} days left`;
}

function jobCard(job) {
    const company = escapeHtml(job.companyName);
    const title = escapeHtml(job.internshipTitle);
    const place = escapeHtml(job.location || labelLocationType(job.locationType));
    const type = escapeHtml(labelLocationType(job.locationType));
    const domain = escapeHtml(job.domain || "Internship");
    const description = escapeHtml(job.description || "");
    const stipend = escapeHtml(job.stipend || "See details");
    const initial = escapeHtml((job.companyName || "B").trim().charAt(0).toUpperCase());
    const deadlineLabel = deadlineRemainingLabel(job);
    const deadlineState = job.status === "EXPIRED" || job.daysRemaining < 0
        ? "expired"
        : job.status === "OPEN" && job.daysRemaining <= 3 ? "approaching" : "";
    return `<article class="job-card">
        <div class="job-topline"><span class="company-mark" aria-hidden="true">${initial}</span>${statusMarkup(job.status)}</div>
        <p class="job-company">${company}</p><h3 class="job-title">${title}</h3>
        <div class="job-meta"><span>⌖ ${place}</span><span>◷ ${type}</span><span>▤ ${domain}</span></div>
        <div class="job-deadline ${deadlineState}"><span>Application deadline</span><strong>${formatDeadlineDate(job.deadline)}</strong><span>${escapeHtml(deadlineLabel)}</span></div>
        <p class="job-description">${description}</p>
        <div class="job-bottom"><strong>${stipend}</strong><a href="/internship.html?id=${encodeURIComponent(job.id)}">View details →</a></div>
    </article>`;
}

function renderJobs(element, jobs, emptyMessage) {
    if (!element) return;
    element.innerHTML = jobs.length ? jobs.map(jobCard).join("") : `<p class="empty-state">${escapeHtml(emptyMessage)}</p>`;
}

async function getInternships() {
    return apiRequest("/api/internships");
}

function setupNavigation() {
    const toggle = document.querySelector(".menu-toggle");
    if (toggle) {
        toggle.addEventListener("click", () => {
            const nav = toggle.closest(".nav-wrap");
            const isOpen = nav.classList.toggle("menu-open");
            toggle.setAttribute("aria-expanded", String(isOpen));
        });
    }
    const year = document.getElementById("currentYear");
    if (year) year.textContent = String(new Date().getFullYear());
}

async function setupHome() {
    const searchForm = document.getElementById("homeSearch");
    searchForm.addEventListener("submit", (event) => {
        event.preventDefault();
        const query = new URLSearchParams();
        const role = document.getElementById("homeRole").value.trim();
        const location = document.getElementById("homeLocation").value.trim();
        if (role) query.set("q", role);
        if (location) query.set("location", location);
        window.location.assign(`/internships.html${query.size ? `?${query}` : ""}`);
    });
    try {
        const internships = await getInternships();
        renderJobs(document.getElementById("featuredJobs"), internships.slice(0, 3), "No internships have been shared yet. Check back soon.");
        renderJobs(document.getElementById("latestJobs"), internships.slice(3, 6), internships.length ? "More opportunities are on the way." : "No internships have been shared yet. Check back soon.");
    } catch (error) {
        document.getElementById("featuredJobs").innerHTML = `<p class="empty-state">${escapeHtml(error.message)}</p>`;
        document.getElementById("latestJobs").innerHTML = "";
    }
}

function stipendAmount(value) {
    const match = String(value || "").replace(/,/g, "").match(/\d+(?:\.\d+)?/);
    return match ? Number(match[0]) : null;
}

async function setupListings() {
    const form = document.getElementById("internshipFilters");
    const params = new URLSearchParams(window.location.search);
    document.getElementById("filterQuery").value = params.get("q") || params.get("role") || "";
    document.getElementById("filterLocation").value = params.get("location") || "";
    document.getElementById("filterType").value = params.get("type") || "";
    const list = document.getElementById("internshipList");
    const count = document.getElementById("resultCount");
    let internships;
    try {
        internships = await getInternships();
    } catch (error) {
        list.innerHTML = `<p class="empty-state">${escapeHtml(error.message)}</p>`;
        count.textContent = "Could not load opportunities.";
        return;
    }
    const updateList = () => {
        const query = document.getElementById("filterQuery").value.trim().toLowerCase();
        const location = document.getElementById("filterLocation").value.trim().toLowerCase();
        const type = document.getElementById("filterType").value;
        const status = document.getElementById("filterStatus").value;
        const minStipend = Number(document.getElementById("filterStipend").value);
        const hasMinStipend = document.getElementById("filterStipend").value !== "";
        const sort = document.getElementById("sortOrder").value;
        const results = internships.filter((job) => {
            const matchesQuery = !query || `${job.internshipTitle} ${job.companyName} ${job.domain}`.toLowerCase().includes(query);
            const matchesLocation = !location || `${job.location} ${labelLocationType(job.locationType)}`.toLowerCase().includes(location);
            const matchesType = !type || String(job.locationType).toUpperCase().replace(/[- ]/g, "_") === type;
            const matchesStatus = !status || job.status === status;
            const amount = stipendAmount(job.stipend);
            const matchesStipend = !hasMinStipend || (amount !== null && amount >= minStipend);
            return matchesQuery && matchesLocation && matchesType && matchesStatus && matchesStipend;
        });
        results.sort((left, right) => sort === "deadline"
            ? String(left.deadline).localeCompare(String(right.deadline))
            : String(right.createdAt).localeCompare(String(left.createdAt)));
        count.textContent = `${results.length} ${results.length === 1 ? "opportunity" : "opportunities"} found`;
        renderJobs(list, results, "No internships match these filters. Try changing your search.");
    };
    form.addEventListener("submit", (event) => { event.preventDefault(); updateList(); });
    ["filterQuery", "filterLocation", "filterType", "filterStatus", "filterStipend", "sortOrder"].forEach((id) => {
        document.getElementById(id).addEventListener("input", updateList);
        document.getElementById(id).addEventListener("change", updateList);
    });
    updateList();
}

async function setupDetail() {
    const container = document.getElementById("internshipDetail");
    const id = new URLSearchParams(window.location.search).get("id");
    if (!id || !/^\d+$/.test(id)) {
        container.innerHTML = '<p class="empty-state">This internship link is incomplete. <a class="text-link" href="/internships.html">Browse opportunities →</a></p>';
        return;
    }
    try {
        const job = await apiRequest(`/api/internships/${encodeURIComponent(id)}`);
        const url = new URL(job.applicationUrl);
        if (!["http:", "https:"].includes(url.protocol)) throw new Error("The application link is invalid.");
        document.title = `${job.internshipTitle} | BharathInternships`;
        const deadlinePassed = job.daysRemaining < 0 || job.status === "EXPIRED";
        const canApply = job.status === "OPEN" && !deadlinePassed;
        const deadlineApproaching = canApply && job.daysRemaining <= 3;
        const remainingLabel = deadlinePassed
            ? "Expired"
            : job.daysRemaining === 0
                ? "Deadline is today"
                : `${job.daysRemaining} ${job.daysRemaining === 1 ? "day" : "days"} remaining`;
        container.innerHTML = `<div class="detail-layout">
            <article class="detail-card">
                <div class="detail-title-row"><div><p class="job-company">${escapeHtml(job.companyName)}</p><h1>${escapeHtml(job.internshipTitle)}</h1><p class="muted">${escapeHtml(job.domain)}</p></div>${statusMarkup(job.status)}</div>
                <div class="job-meta"><span>⌖ ${escapeHtml(job.location)}</span><span>◷ ${escapeHtml(labelLocationType(job.locationType))}</span><span>▤ ${escapeHtml(job.duration)}</span></div>
                <section class="detail-section"><h2>About this internship</h2><p>${escapeHtml(job.description)}</p></section>
                <section class="detail-section"><h2>Required skills</h2><p>${escapeHtml(job.requiredSkills)}</p></section>
                <section class="detail-section"><h2>Eligibility</h2><p>${escapeHtml(job.eligibility)}</p></section>
            </article>
            <aside class="detail-sidebar"><h2>Opportunity details</h2>
                <div class="detail-fact"><span>Company</span><strong>${escapeHtml(job.companyName)}</strong></div>
                <div class="detail-fact"><span>Location</span><strong>${escapeHtml(job.location)} · ${escapeHtml(labelLocationType(job.locationType))}</strong></div>
                <div class="detail-fact"><span>Stipend</span><strong>${escapeHtml(job.stipend)}</strong></div>
                <div class="detail-fact"><span>Duration</span><strong>${escapeHtml(job.duration)}</strong></div>
                <div class="detail-deadline ${deadlinePassed ? "expired" : deadlineApproaching ? "approaching" : ""}">
                    <span>Application closing date</span>
                    <strong>${formatDeadlineDate(job.deadline)}</strong>
                    <span>${escapeHtml(remainingLabel)}</span>
                </div>
                ${deadlineApproaching ? `<p class="deadline-warning" role="status">${job.daysRemaining === 0 ? "Deadline is today — apply before it closes." : `Deadline approaching — apply within ${job.daysRemaining} ${job.daysRemaining === 1 ? "day" : "days"}.`}</p>` : ""}
                <div class="detail-fact"><span>Status</span><strong>${escapeHtml(job.status)}</strong></div>
                ${deadlinePassed
                    ? '<button class="button button-primary" type="button" disabled>Apply Now</button><p class="deadline-closed" role="alert">Applications closed. The deadline for this internship has expired.</p>'
                    : canApply
                        ? `<a class="button button-primary" href="${escapeHtml(url.href)}" target="_blank" rel="ugc nofollow noopener noreferrer">Apply Now <span>↗</span></a>`
                        : '<button class="button button-primary" type="button" disabled>Apply Now</button><p class="muted">Applications are not currently open for this internship.</p>'}
                <p class="muted" style="font-size:.72rem">External destination: <strong>${escapeHtml(url.host)}</strong>. This community-submitted link has not been verified by BharathInternships. Check the domain before sharing personal information.</p>
            </aside>
        </div>`;
    } catch (error) {
        container.innerHTML = `<p class="empty-state">${escapeHtml(error.message)} <a class="text-link" href="/internships.html">Browse opportunities →</a></p>`;
    }
}

async function setupDashboard() {
    const message = document.getElementById("dashboardMessage");
    let currentUser;
    try {
        currentUser = await apiRequest("/api/auth/me");
    } catch (error) {
        showNotice(message, error.message, true);
        return;
    }
    document.getElementById("welcomeName").textContent = currentUser.fullName.split(" ")[0];
    document.getElementById("navUser").textContent = currentUser.fullName;
    document.getElementById("profileName").textContent = currentUser.fullName;
    document.getElementById("profileEmail").textContent = currentUser.email;
    let allInternships;
    let submissions;
    try {
        [allInternships, submissions] = await Promise.all([
            getInternships(),
            apiRequest("/api/internships/my-submissions")
        ]);
    } catch (error) {
        showNotice(message, error.message, true);
        return;
    }
    const updateDashboardStats = () => {
        document.getElementById("statAvailable").textContent = allInternships.filter((job) => job.status === "OPEN").length;
        document.getElementById("statMine").textContent = submissions.length;
        document.getElementById("statActive").textContent = submissions.filter((job) => job.status === "OPEN").length;
        document.getElementById("statClosed").textContent = submissions.filter((job) => job.status !== "OPEN").length;
    };
    updateDashboardStats();
    const list = document.getElementById("myInternships");
    const renderSubmissions = () => {
        list.innerHTML = submissions.length ? submissions.map((job) => `<article class="submission-item">
            <div><h3><a href="/internship.html?id=${encodeURIComponent(job.id)}">${escapeHtml(job.internshipTitle)}</a></h3>
                <p>${escapeHtml(job.companyName)} · ${escapeHtml(job.location)} · ${escapeHtml(job.status)}</p>
                <p>Deadline: ${formatDeadlineDate(job.deadline)} · ${escapeHtml(deadlineRemainingLabel(job))}</p></div>
            <div class="submission-actions"><button class="small-button" type="button" data-edit="${escapeHtml(job.id)}">Edit</button><button class="small-button danger" type="button" data-delete="${escapeHtml(job.id)}">Delete</button></div>
        </article>`).join("") : '<p class="empty-state">You haven’t shared an internship yet. Post an opportunity to help someone take their next step.</p>';
    };
    renderSubmissions();
    const postPanel = document.querySelector(".post-panel");
    const form = document.getElementById("internshipForm");
    let editingId = null;
    const openForm = (job = null) => {
        editingId = job ? job.id : null;
        form.reset();
        document.getElementById("postFormTitle").textContent = job ? "Edit internship" : "Post an internship";
        document.getElementById("saveInternship").textContent = job ? "Save changes" : "Publish internship";
        if (job) {
            Object.entries(job).forEach(([key, value]) => {
                const field = form.elements.namedItem(key);
                if (!field) return;
                field.value = key === "locationType"
                    ? labelLocationType(value).toUpperCase().replace(/[- ]/g, "_")
                    : value ?? "";
            });
        }
        postPanel.hidden = false;
        postPanel.scrollIntoView({ behavior: "smooth", block: "start" });
    };
    const closeForm = () => { postPanel.hidden = true; editingId = null; form.reset(); };
    document.getElementById("showPostForm").addEventListener("click", () => openForm());
    document.getElementById("closePostForm").addEventListener("click", closeForm);
    document.getElementById("cancelPostForm").addEventListener("click", closeForm);
    document.querySelector('.side-link[href="#postInternship"]').addEventListener("click", (event) => {
        event.preventDefault();
        openForm();
    });
    list.addEventListener("click", async (event) => {
        const editButton = event.target.closest("[data-edit]");
        const deleteButton = event.target.closest("[data-delete]");
        if (editButton) {
            openForm(submissions.find((job) => String(job.id) === editButton.dataset.edit));
        } else if (deleteButton) {
            const selected = submissions.find((job) => String(job.id) === deleteButton.dataset.delete);
            if (!selected || !window.confirm(`Delete "${selected.internshipTitle}"? This cannot be undone.`)) return;
            deleteButton.disabled = true;
            try {
                await apiRequest(`/api/internships/${encodeURIComponent(selected.id)}`, { method: "DELETE" });
                submissions = submissions.filter((job) => job.id !== selected.id);
                allInternships = allInternships.filter((job) => job.id !== selected.id);
                updateDashboardStats();
                renderSubmissions();
                showNotice(message, "Internship deleted.");
            } catch (error) {
                deleteButton.disabled = false;
                showNotice(message, error.message, true);
            }
        }
    });
    form.addEventListener("submit", async (event) => {
        event.preventDefault();
        if (!form.reportValidity()) return;
        const button = document.getElementById("saveInternship");
        button.disabled = true;
        const wasEditing = Boolean(editingId);
        const payload = Object.fromEntries(new FormData(form).entries());
        try {
            const saved = await apiRequest(editingId ? `/api/internships/${encodeURIComponent(editingId)}` : "/api/internships", {
                method: editingId ? "PUT" : "POST", body: payload
            });
            if (editingId) {
                submissions = submissions.map((job) => job.id === saved.id ? saved : job);
                allInternships = allInternships.map((job) => job.id === saved.id ? saved : job);
            } else {
                submissions.unshift(saved);
                allInternships.unshift(saved);
            }
            updateDashboardStats();
            renderSubmissions();
            closeForm();
            showNotice(message, wasEditing ? "Your internship was updated." : "Your internship was published.");
        } catch (error) {
            showNotice(message, error.message, true);
        } finally {
            button.disabled = false;
        }
    });
    document.getElementById("logoutButton").addEventListener("click", async (event) => {
        const button = event.currentTarget;
        button.disabled = true;
        try {
            await apiRequest("/api/auth/logout", { method: "POST" });
            window.location.assign("/login.html");
        } catch (error) {
            button.disabled = false;
            showNotice(message, error.message, true);
        }
    });
}

setupNavigation();
const page = document.body.dataset.page;
if (page !== "dashboard") setupPublicAuthNavigation();
if (page === "home") setupHome();
if (page === "internships") setupListings();
if (page === "detail") setupDetail();
if (page === "dashboard") setupDashboard();
