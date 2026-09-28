document.addEventListener("DOMContentLoaded", function () {

    /* ACTIVE CHILD MENU */
    document.querySelectorAll(".submenu-link").forEach(function(link){

        link.addEventListener("click", function(){

            /* REMOVE OLD ACTIVE */
            document.querySelectorAll(".submenu-link").forEach(function(item){
                item.classList.remove("active");
            });

            /* SET ACTIVE */
            this.classList.add("active");

        });

    });

});


function toggleTree(element) {

    let submenu = element.nextElementSibling;
    let icon = element.querySelector(".plus-icon");

    /* CLOSE OTHER MENUS */
    document.querySelectorAll(".tree-parent").forEach(function(parent){

        if(parent !== element){

            parent.classList.remove("active");

            let otherSubmenu = parent.nextElementSibling;

            if(otherSubmenu){
                otherSubmenu.style.display = "none";
            }

            let otherIcon = parent.querySelector(".plus-icon");

            if(otherIcon){
                otherIcon.innerHTML = "+";
            }
        }
    });

    /* TOGGLE CURRENT MENU */
    if(submenu.style.display === "block"){

        submenu.style.display = "none";
        icon.innerHTML = "+";
        element.classList.remove("active");

    }else{

        submenu.style.display = "block";
        icon.innerHTML = "−";
        element.classList.add("active");
    }
}

//------------------------------

/* =========================================
   EXPAND ALL MENUS
========================================= */

function expandAll() {

    document.querySelectorAll(".submenu").forEach(function(submenu) {

        submenu.style.display = "block";

    });

    document.querySelectorAll(".tree-parent").forEach(function(parent) {

        parent.classList.add("active");

        let icon = parent.querySelector(".plus-icon");

        if(icon){
            icon.innerHTML = "−";
        }

    });
}


/* =========================================
   COLLAPSE ALL MENUS
========================================= */

function collapseAll() {

    document.querySelectorAll(".submenu").forEach(function(submenu) {

        submenu.style.display = "none";

    });

    document.querySelectorAll(".tree-parent").forEach(function(parent) {

        parent.classList.remove("active");

        let icon = parent.querySelector(".plus-icon");

        if(icon){
            icon.innerHTML = "+";
        }

    });
}


/* =========================================
   TOGGLE SINGLE TREE MENU
========================================= */

function toggleTree(element) {

    let submenu = element.nextElementSibling;
    let icon = element.querySelector(".plus-icon");

    /* CLOSE OTHER OPEN MENUS */
    document.querySelectorAll(".tree-parent").forEach(function(parent){

        if(parent !== element){

            parent.classList.remove("active");

            let otherSubmenu = parent.nextElementSibling;

            if(otherSubmenu){
                otherSubmenu.style.display = "none";
            }

            let otherIcon = parent.querySelector(".plus-icon");

            if(otherIcon){
                otherIcon.innerHTML = "+";
            }
        }
    });

    /* TOGGLE CURRENT */
    if(submenu.style.display === "block"){

        submenu.style.display = "none";
        icon.innerHTML = "+";
        element.classList.remove("active");

    }else{

        submenu.style.display = "block";
        icon.innerHTML = "−";
        element.classList.add("active");
    }
}


/* =========================================
   ACTIVE SUBMENU
========================================= */

document.addEventListener("DOMContentLoaded", function () {

    document.querySelectorAll(".submenu-link").forEach(function(link){

        link.addEventListener("click", function(){

            /* REMOVE OLD ACTIVE */
            document.querySelectorAll(".submenu-link").forEach(function(item){

                item.classList.remove("active");

            });

            /* SET ACTIVE */
            this.classList.add("active");

        });

    });

});