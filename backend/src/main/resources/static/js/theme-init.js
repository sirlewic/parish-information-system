/* Runs in <head>, before the stylesheet, so there is no flash of the wrong theme.
   Order of choice: saved choice, then operating system, then light. */
(function () {
    var KEY = 'parish-theme';
    var root = document.documentElement;

    function saved() {
        try {
            return localStorage.getItem(KEY);
        } catch (e) {
            return null;
        }
    }

    function systemPref() {
        return window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
    }

    function themeColor() {
        var meta = document.querySelector('meta[name="theme-color"]');
        if (!meta) return;
        var bg = getComputedStyle(root).getPropertyValue('--primary').trim();
        if (bg) meta.setAttribute('content', bg);
    }

    function apply(theme) {
        root.setAttribute('data-theme', theme);
        themeColor();
    }

    apply(saved() || systemPref());

    // Sidebar state (collapsed or open), applied before paint like the theme.
    var SIDE = 'parish-side';

    function sideSaved() {
        try {
            return localStorage.getItem(SIDE);
        } catch (e) {
            return null;
        }
    }

    if (sideSaved() === 'collapsed') root.setAttribute('data-side', 'collapsed');

    window.parishSide = {
        toggle: function () {
            var collapsed = root.getAttribute('data-side') === 'collapsed';
            if (collapsed) {
                root.removeAttribute('data-side');
            } else {
                root.setAttribute('data-side', 'collapsed');
            }
            try {
                localStorage.setItem(SIDE, collapsed ? 'open' : 'collapsed');
            } catch (e) { /* private mode */
            }
            var b = document.querySelector('.dash-collapse');
            if (b) {
                b.setAttribute('aria-expanded', String(collapsed));
            }
        }
    };

    window.parishTheme = {
        toggle: function () {
            var next = root.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
            try {
                localStorage.setItem(KEY, next);
            } catch (e) { /* private mode: still switch for this page */
            }
            apply(next);
        }
    };

    document.addEventListener('DOMContentLoaded', function () {
        themeColor();
        var b = document.querySelector('.dash-collapse');
        if (b) {
            b.setAttribute('aria-expanded', String(root.getAttribute('data-side') !== 'collapsed'));
        }
    });
})();
