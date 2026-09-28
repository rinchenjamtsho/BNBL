
document.addEventListener("DOMContentLoaded", function () {

    const generateFinalMeritBtn = document.getElementById("generateFinalMeritBtn");

    if (generateFinalMeritBtn) {

        generateFinalMeritBtn.addEventListener("click", function () {

            const btn = this;

            btn.classList.add("disabled");
            btn.style.pointerEvents = "none";

            btn.classList.remove("btn-success");
            btn.classList.add("btn-warning");

            btn.innerHTML = `
                <span class="spinner-border spinner-border-sm me-2"></span>
                Generating Final Merit Ranking...
            `;
        });
    }

    const approveBtn = document.getElementById("approveBtn1234");

    if (approveBtn) {

        approveBtn.addEventListener("click", function () {

            const btn = this;

            btn.disabled = true;

            btn.innerHTML = `
                <span class="spinner-border spinner-border-sm me-2"></span>
                Approving...
            `;
        });
    }

});