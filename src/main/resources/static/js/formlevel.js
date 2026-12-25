/**
 * User Role Mapping Form
 * Created on: 11/04/2026
 */

document.addEventListener("DOMContentLoaded", function () {

    const userSelect = document.getElementById("userSelect");

    // Exit if dropdown is not available on this page
    if (!userSelect) {
        console.warn("userSelect element not found.");
        return;
    }

    userSelect.addEventListener("change", function () {

        const userId = this.value;

        // Uncheck all role checkboxes
        document.querySelectorAll("input[name='roleIds']")
            .forEach(checkbox => {
                checkbox.checked = false;
            });

        // No user selected
        if (!userId) {
            return;
        }

        console.log("Selected User ID:", userId);

        fetch(`/api/userroles?userId=${userId}`)
            .then(response => {

                if (!response.ok) {
                    throw new Error(
                        `HTTP Error: ${response.status}`
                    );
                }

                return response.json();
            })
            .then(roleIds => {

                console.log("Assigned Roles:", roleIds);

                roleIds.forEach(roleId => {

                    const checkbox =
                        document.getElementById(`role-${roleId}`);

                    if (checkbox) {
                        checkbox.checked = true;
                    }
                });

            })
            .catch(error => {
                console.error(
                    "Failed to load user roles:",
                    error
                );
            });

    });

});