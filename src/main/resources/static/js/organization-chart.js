document.addEventListener("DOMContentLoaded", function () {
    const tree = document.getElementById("organizationTree");
    const searchInput = document.getElementById("organizationSearch");
    const departmentSelect = document.getElementById("organizationDepartment");
    const resetButton = document.getElementById("organizationReset");
    const noResults = document.getElementById("organizationNoResults");
    const roleSelect = document.getElementById("organizationRole");
    const managerSelect = document.getElementById("organizationManager");
    const roots = tree
        ? Array.from(tree.children).filter(function (node) {
            return node.classList.contains("organization-node");
        })
        : [];

    function normalize(value) {
        return (value || "").trim().toLocaleLowerCase();
    }

    function matches(element, search, department) {
        return (!search || normalize(element.dataset.search).includes(search))
            && (!department || normalize(element.dataset.department) === department);
    }

    function applyFilters() {
        if (!tree) {
            return;
        }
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

    if (tree && searchInput && departmentSelect && resetButton && noResults) {
        searchInput.addEventListener("input", applyFilters);
        departmentSelect.addEventListener("change", applyFilters);
        resetButton.addEventListener("click", function () {
            searchInput.value = "";
            departmentSelect.value = "";
            applyFilters();
        });
    }

    if (roleSelect && managerSelect) {
        const managerOptions = Array.from(managerSelect.options).filter(function (option) {
            return option.value !== "";
        });

        function updateManagerOptions() {
            const selectedRole = roleSelect.options[roleSelect.selectedIndex];
            const requiredParentRole = selectedRole ? selectedRole.dataset.parentRole : "";
            managerOptions.forEach(function (option) {
                const allowed = option.dataset.role === requiredParentRole;
                option.hidden = !allowed;
                option.disabled = !allowed;
                if (!allowed && option.selected) {
                    managerSelect.value = "";
                }
            });
            managerSelect.disabled = roleSelect.value === "CEO";
        }

        roleSelect.addEventListener("change", updateManagerOptions);
        updateManagerOptions();
    }
});
