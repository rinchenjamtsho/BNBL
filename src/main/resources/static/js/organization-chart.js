document.addEventListener("DOMContentLoaded", function () {
    const departments = document.getElementById("organizationDepartments");
    if (!departments) {
        return;
    }

    const searchInput = document.getElementById("organizationSearch");
    const departmentSelect = document.getElementById("organizationDepartment");
    const resetButton = document.getElementById("organizationReset");
    const noResults = document.getElementById("organizationNoResults");
    const sections = Array.from(departments.querySelectorAll(".department-section"));
    const viewButtons = Array.from(document.querySelectorAll(".organization-view-toggle [data-view]"));

    function normalize(value) {
        return (value || "").trim().toLocaleLowerCase();
    }

    function matches(element, search, department) {
        return (!search || normalize(element.dataset.search).includes(search))
            && (!department || normalize(element.dataset.department) === department);
    }

    function applyFilters() {
        const search = normalize(searchInput.value);
        const department = normalize(departmentSelect.value);
        const view = departments.dataset.view;
        const visibleSections = sections.reduce(function (count, section) {
            const chartPeople = Array.from(section.querySelectorAll(
                ".department-head[data-search], .team-card[data-search]"));
            const listPeople = Array.from(section.querySelectorAll(".department-list-view tbody tr[data-search]"));
            chartPeople.concat(listPeople).forEach(function (person) {
                person.hidden = !matches(person, search, department);
            });
            const activePeople = view === "list" ? listPeople : chartPeople;
            const hasVisiblePeople = activePeople.some(function (person) {
                return !person.hidden;
            });
            section.hidden = !hasVisiblePeople;
            return hasVisiblePeople ? count + 1 : count;
        }, 0);
        noResults.hidden = visibleSections > 0;
    }

    searchInput.addEventListener("input", applyFilters);
    departmentSelect.addEventListener("change", applyFilters);
    resetButton.addEventListener("click", function () {
        searchInput.value = "";
        departmentSelect.value = "";
        applyFilters();
    });

    viewButtons.forEach(function (button) {
        button.addEventListener("click", function () {
            departments.dataset.view = button.dataset.view;
            viewButtons.forEach(function (viewButton) {
                const isActive = viewButton === button;
                viewButton.classList.toggle("is-active", isActive);
                viewButton.setAttribute("aria-pressed", String(isActive));
            });
            applyFilters();
        });
    });

    departments.querySelectorAll(".department-collapse").forEach(function (button) {
        button.addEventListener("click", function () {
            const isExpanded = button.getAttribute("aria-expanded") === "true";
            const body = document.getElementById(button.getAttribute("aria-controls"));
            button.setAttribute("aria-expanded", String(!isExpanded));
            button.setAttribute("aria-label", isExpanded ? "Expand department" : "Collapse department");
            body.hidden = isExpanded;
        });
    });

    applyFilters();
});
