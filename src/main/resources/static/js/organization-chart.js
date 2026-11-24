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

    function filterNode(node, search, department) {
        const card = node.querySelector(":scope > .organization-card");
        const childList = node.querySelector(":scope > .organization-children");
        const children = childList
            ? Array.from(childList.children).filter(function (child) {
                return child.classList.contains("organization-node");
            })
            : [];
        const hasMatchingDescendant = children.reduce(function (hasMatch, child) {
            return filterNode(child, search, department) || hasMatch;
        }, false);
        const searchMatches = !search || normalize(node.dataset.search).includes(search);
        const departmentMatches = !department || normalize(node.dataset.department) === department;
        const nodeMatches = searchMatches && departmentMatches;
        node.hidden = !nodeMatches && !hasMatchingDescendant;
        card.classList.toggle("is-context", !nodeMatches && hasMatchingDescendant);
        return !node.hidden;
    }

    function applyFilters() {
        if (!tree) {
            return;
        }
        const search = normalize(searchInput.value);
        const department = normalize(departmentSelect.value);
        const visibleRoots = roots.reduce(function (count, root) {
            return filterNode(root, search, department) ? count + 1 : count;
        }, 0);
        noResults.hidden = visibleRoots > 0;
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
