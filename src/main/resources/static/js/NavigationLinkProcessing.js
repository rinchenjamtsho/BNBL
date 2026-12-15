document.addEventListener("click", function (event) {
    const link = event.target.closest("a[data-processing-link]");
    if (!link || event.defaultPrevented || event.button !== 0
            || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey
            || link.target === "_blank" || link.getAttribute("aria-busy") === "true") {
        return;
    }

    link.classList.add("is-processing");
    link.setAttribute("aria-busy", "true");
    link.setAttribute("aria-disabled", "true");
    link.textContent = "Processing...";
});
