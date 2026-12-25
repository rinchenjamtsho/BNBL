
function saveStudentProfile() {

    alert("@@@Calling Ajax");

    let form =
        document.getElementById(
            "studentProfileForm");

    let formData =
        new FormData(form);

    // ======================================
    // CSRF TOKEN
    // ======================================

    let csrfToken =
        document.querySelector(
            'input[name="_csrf"]').value;

    // ======================================
    // AJAX CALL
    // ======================================

    fetch('/service/student-profile/save', {

        method: 'POST',

        headers: {
            'X-CSRF-TOKEN': csrfToken
        },

        body: formData

    })

    // ======================================
    // HANDLE RESPONSE
    // ======================================

    .then(async response => {

        const text =
            await response.text();

        console.log(
            "RAW RESPONSE:",
            text);

        try {

            return JSON.parse(text);

        }
        catch (e) {

            throw new Error(
                "Invalid JSON response");
        }
    })

    .then(data => {

        let responseDiv =
            document.getElementById(
                "responseMessage");

        // SUCCESS
        if (data.status === "SUCCESS") {

            responseDiv.innerHTML = `

                <div class="alert alert-success alert-dismissible fade show">

                    ${data.message}

                    <button type="button"
                            class="btn-close"
                            data-bs-dismiss="alert">
                    </button>

                </div>
            `;

            setTimeout(() => {

                bootstrap.Modal
                    .getInstance(
                        document.getElementById(
                            'studentProfileModal'))
                    .hide();

            }, 2000);
        }

        // ERROR
        else {

            responseDiv.innerHTML = `

                <div class="alert alert-danger alert-dismissible fade show">

                    ${data.message}

                    <button type="button"
                            class="btn-close"
                            data-bs-dismiss="alert">
                    </button>

                </div>
            `;
        }
    })

    .catch(error => {

        console.error(error);

        document.getElementById(
            "responseMessage").innerHTML = `

            <div class="alert alert-danger">

                ${error.message}

            </div>
        `;
    });
}