/*
 * PmsPopup: small centred message card over a dimmed page (replaces alert()).
 *
 *   PmsPopup.show({
 *       type: "success" | "error" | "warning",   // default "success"
 *       title: "Saved successfully",
 *       message: "Menu access for this role has been updated.",
 *       buttonText: "OK",                        // optional
 *       onClose: function () { ... }             // optional
 *   });
 *
 * Pages inside the dashboard iframe draw the popup in the main window, so the
 * dim covers the sidebar and header too. Styles are injected; no CSS file needed.
 */
(function () {
	var STYLE_ID = "pms-popup-styles";

	var CSS = ""
		+ ".pms-popup-backdrop{position:fixed;inset:0;z-index:3000;display:flex;align-items:center;justify-content:center;"
		+ "padding:16px;background:rgba(23,28,64,.55);opacity:0;transition:opacity .2s ease;}"
		+ ".pms-popup-backdrop.is-open{opacity:1;}"
		+ ".pms-popup{width:100%;max-width:300px;box-sizing:border-box;padding:20px 20px 16px;border-radius:10px;"
		+ "background:#fff;text-align:center;box-shadow:0 24px 60px rgba(0,0,0,.35);"
		+ "font-family:'Segoe UI',system-ui,-apple-system,Roboto,Arial,sans-serif;"
		+ "transform:translateY(12px) scale(.97);transition:transform .2s ease;}"
		+ ".pms-popup-backdrop.is-open .pms-popup{transform:none;}"
		+ ".pms-popup-icon{width:40px;height:40px;margin:0 auto 10px;border-radius:50%;display:flex;"
		+ "align-items:center;justify-content:center;}"
		+ ".pms-popup-icon svg{width:20px;height:20px;}"
		+ ".pms-popup-success .pms-popup-icon{background:#E6F4EC;color:#1E7B4A;}"
		+ ".pms-popup-error .pms-popup-icon{background:#FDECEA;color:#B42318;}"
		+ ".pms-popup-warning .pms-popup-icon{background:#FDF3E1;color:#9A5B00;}"
		+ ".pms-popup .pms-popup-title{margin:0 0 4px;font-family:inherit !important;font-size:14px !important;"
		+ "font-weight:700 !important;line-height:1.3;letter-spacing:0;color:#252D60;}"
		+ ".pms-popup .pms-popup-message{margin:0 0 14px;font-family:inherit !important;font-size:12.5px !important;line-height:1.5;color:#3D4358;}"
		+ ".pms-popup .pms-popup-btn{min-width:76px;height:32px;padding:0 18px;border:0;border-bottom:3px solid #E31E24;"
		+ "border-radius:6px;background:#252D60;color:#fff;font-family:inherit !important;font-size:13px !important;font-weight:600;cursor:pointer;}"
		+ ".pms-popup-btn:hover{background:#171C40;}"
		+ ".pms-popup-btn:focus-visible{outline:3px solid #E31E24;outline-offset:2px;}"
		+ "@media (prefers-reduced-motion:reduce){.pms-popup-backdrop,.pms-popup{transition:none;}}";

	var ICONS = {
		success: '<path d="M5 13l4 4L19 7"/>',
		error: '<path d="M12 7v6M12 17h.01"/>',
		warning: '<path d="M12 7v6M12 17h.01"/>'
	};

	// Draw in the main window when this page is inside the same-origin iframe
	function targetDocument() {
		try {
			if (window.top !== window.self && window.top.document) return window.top.document;
		} catch (e) { /* different origin: fall back to this page */ }
		return document;
	}

	function ensureStyles(doc) {
		if (doc.getElementById(STYLE_ID)) return;
		var style = doc.createElement("style");
		style.id = STYLE_ID;
		style.textContent = CSS;
		doc.head.appendChild(style);
	}

	function show(options) {
		options = options || {};
		var type = ICONS[options.type] ? options.type : "success";
		var doc = targetDocument();
		ensureStyles(doc);

		var previousFocus = document.activeElement;

		var backdrop = doc.createElement("div");
		backdrop.className = "pms-popup-backdrop";

		var card = doc.createElement("div");
		card.className = "pms-popup pms-popup-" + type;
		card.setAttribute("role", type === "success" ? "dialog" : "alertdialog");
		card.setAttribute("aria-modal", "true");
		card.setAttribute("aria-labelledby", "pms-popup-title");
		card.setAttribute("aria-describedby", "pms-popup-message");
		card.innerHTML =
			'<div class="pms-popup-icon" aria-hidden="true">'
			+ '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" '
			+ 'stroke-linecap="round" stroke-linejoin="round">' + ICONS[type] + '</svg></div>'
			+ '<h2 class="pms-popup-title" id="pms-popup-title"></h2>'
			+ '<p class="pms-popup-message" id="pms-popup-message"></p>'
			+ '<button type="button" class="pms-popup-btn"></button>';

		// textContent, so server messages are never parsed as HTML
		card.querySelector(".pms-popup-title").textContent = options.title || "Saved successfully";
		var messageEl = card.querySelector(".pms-popup-message");
		if (options.message) messageEl.textContent = options.message;
		else messageEl.remove();
		var button = card.querySelector(".pms-popup-btn");
		button.textContent = options.buttonText || "OK";

		backdrop.appendChild(card);
		doc.body.appendChild(backdrop);

		var closed = false;
		function close() {
			if (closed) return;
			closed = true;
			doc.removeEventListener("keydown", onKey, true);
			backdrop.classList.remove("is-open");
			setTimeout(function () { backdrop.remove(); }, 200);
			if (previousFocus && previousFocus.focus) previousFocus.focus();
			if (typeof options.onClose === "function") options.onClose();
		}

		function onKey(e) {
			if (e.key === "Escape" || e.key === "Enter") {
				e.preventDefault();
				close();
			} else if (e.key === "Tab") {
				e.preventDefault(); // only one control: keep focus on OK
				button.focus();
			}
		}

		button.addEventListener("click", close);
		backdrop.addEventListener("click", function (e) { if (e.target === backdrop) close(); });
		doc.addEventListener("keydown", onKey, true);

		requestAnimationFrame(function () {
			backdrop.classList.add("is-open");
			button.focus();
		});
	}

	window.PmsPopup = { show: show };
})();
