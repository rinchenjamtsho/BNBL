function setTreeExpanded(parent, expanded) {
	const submenu = parent.nextElementSibling;
	if (!submenu || !submenu.classList.contains("submenu")) return;

	submenu.style.display = expanded ? "block" : "none";
	parent.classList.toggle("active", expanded);
	parent.setAttribute("aria-expanded", String(expanded));

	const icon = parent.querySelector(".plus-icon");
	if (icon) icon.textContent = expanded ? "\u2212" : "+";
}

function toggleTree(element) {
	const shouldExpand = element.getAttribute("aria-expanded") !== "true";

	document.querySelectorAll(".tree-parent").forEach(function(parent) {
		if (parent !== element) setTreeExpanded(parent, false);
	});

	setTreeExpanded(element, shouldExpand);
}

function expandAll() {
	document.querySelectorAll(".tree-parent").forEach(function(parent) {
		setTreeExpanded(parent, true);
	});
}

function collapseAll() {
	document.querySelectorAll(".tree-parent").forEach(function(parent) {
		setTreeExpanded(parent, false);
	});
}
