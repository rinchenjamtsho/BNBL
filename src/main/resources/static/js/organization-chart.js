document.addEventListener("DOMContentLoaded", function () {
    const tree = document.getElementById("organizationTree");
    if (!tree) {
        return;
    }

    const searchInput = document.getElementById("organizationSearch");
    const departmentSelect = document.getElementById("organizationDepartment");
    const resetButton = document.getElementById("organizationReset");
    const noResults = document.getElementById("organizationNoResults");
    const roots = Array.from(tree.children).filter(function (node) {
        return node.classList.contains("organization-node");
    });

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
        const search = normalize(searchInput.value);
        const department = normalize(departmentSelect.value);
        const visibleRoots = roots.reduce(function (count, root) {
            return filterNode(root, search, department) ? count + 1 : count;
        }, 0);
        noResults.hidden = visibleRoots > 0;
    }

    searchInput.addEventListener("input", applyFilters);
    departmentSelect.addEventListener("change", applyFilters);
    resetButton.addEventListener("click", function () {
        searchInput.value = "";
        departmentSelect.value = "";
        applyFilters();
    });
});
