/*
 * Top notification bar: shows the first .top-toast on the page, slides it
 * down, and hides it when the countdown line runs out or ✕ is clicked.
 * Styles: /css/top-toast.css
 */
(function () {
	function init() {
		var toast = document.querySelector(".top-toast");
		if (!toast) return;

		var progress = toast.querySelector(".toast-progress");
		var closeBtn = toast.querySelector(".toast-close");
		var closed = false;

		function closeToast() {
			if (closed) return;
			closed = true;
			toast.classList.remove("is-open");
			setTimeout(function () { toast.remove(); }, 400);
		}

		toast.classList.add("is-visible");
		// wait a frame so the slide-down transition runs
		requestAnimationFrame(function () {
			requestAnimationFrame(function () { toast.classList.add("is-open"); });
		});

		if (progress) progress.addEventListener("animationend", closeToast);
		if (closeBtn) closeBtn.addEventListener("click", closeToast);
	}

	if (document.readyState === "loading") {
		document.addEventListener("DOMContentLoaded", init);
	} else {
		init();
	}
})();
