/*
 * Stops double submits. Once a form is sent, its buttons are disabled so a second click cannot create a second
 * record (or a second "duplicate" error page).
 *
 * Two kinds of form need special care:
 *   - a form that opens its answer in a new tab (the certificate print form): the page stays here, so the
 *     buttons are enabled again after a few seconds;
 *   - a form with data-refresh (also the print form): the status on this page changes because of the click,
 *     so the page reloads shortly afterwards and shows the new status.
 * A form with data-no-lock is left alone.
 */
(function () {
    'use strict';

    function lock(form) {
        var buttons = form.querySelectorAll('button[type="submit"], button:not([type]), input[type="submit"]');
        buttons.forEach(function (b) {
            b.disabled = true;
        });
        return buttons;
    }

    function unlock(buttons) {
        buttons.forEach(function (b) {
            b.disabled = false;
        });
    }

    document.addEventListener('submit', function (e) {
        var form = e.target;
        if (!(form instanceof HTMLFormElement) || e.defaultPrevented || form.hasAttribute('data-no-lock')) {
            return;
        }
        // Disable after the browser has collected the form data, not before.
        setTimeout(function () {
            var buttons = lock(form);
            if (form.target === '_blank') {
                setTimeout(function () {
                    unlock(buttons);
                }, 4000);
            }
        }, 0);
        if (form.hasAttribute('data-refresh')) {
            setTimeout(function () {
                window.location.reload();
            }, 1500);
        }
    });

    // Coming back with the Back button can restore the page with its buttons still disabled.
    window.addEventListener('pageshow', function (e) {
        if (e.persisted) {
            document.querySelectorAll('form button:disabled').forEach(function (b) {
                b.disabled = false;
            });
        }
    });
})();
