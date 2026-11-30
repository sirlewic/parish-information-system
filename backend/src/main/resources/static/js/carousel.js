/* Notice carousel. Markup: templates/fragments/carousel.html. Look: components.css, section CAROUSEL.
   Behaviour:
   - loops forever; moves on by itself every AUTO_MS
   - when the visitor uses the arrows, dots, keys or swipes, the next automatic move waits MANUAL_MS
   - shows at most MAX_DOTS dots at a time; the window of dots follows the current slide
   - stays still while the pointer is over it, while the tab is hidden, and for people who ask for reduced motion
   Change the three numbers below to tune it. */
(function () {
    var AUTO_MS = 7000;      // 5 to 10 seconds
    var MANUAL_MS = 20000;   // pause after the visitor takes control
    var MAX_DOTS = 5;

    var reduce = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    function init(root) {
        var slides = Array.prototype.slice.call(root.querySelectorAll('.slide'));
        var n = slides.length;
        var dotsBox = root.querySelector('.car-dots');
        var prev = root.querySelector('.car-prev');
        var next = root.querySelector('.car-next');
        var idx = 0, timer = null, hovering = false;

        if (n < 2) {                       // nothing to scroll through
            if (prev) prev.hidden = true;
            if (next) next.hidden = true;
            if (dotsBox) dotsBox.hidden = true;
            return;
        }

        function windowStart() {
            if (n <= MAX_DOTS) return 0;
            return Math.max(0, Math.min(idx - Math.floor(MAX_DOTS / 2), n - MAX_DOTS));
        }

        function renderDots() {
            var start = windowStart();
            var count = Math.min(n, MAX_DOTS);
            dotsBox.innerHTML = '';
            for (var i = 0; i < count; i++) {
                var slideNo = start + i;
                var b = document.createElement('button');
                b.type = 'button';
                b.className = 'car-dot' + (slideNo === idx ? ' is-active' : '');
                // dots at the edge of a longer list are drawn smaller: a hint that more slides lie beyond
                if (n > MAX_DOTS && ((i === 0 && start > 0) || (i === count - 1 && start + count < n))) {
                    b.className += ' is-edge';
                }
                b.setAttribute('aria-label', 'Show notice ' + (slideNo + 1) + ' of ' + n);
                if (slideNo === idx) b.setAttribute('aria-current', 'true');
                (function (target) {
                    b.addEventListener('click', function () {
                        go(target, true);
                    });
                })(slideNo);
                dotsBox.appendChild(b);
            }
        }

        function show(i) {
            idx = (i + n) % n;
            slides.forEach(function (s, k) {
                var on = k === idx;
                s.classList.toggle('is-active', on);
                s.setAttribute('aria-hidden', on ? 'false' : 'true');
            });
            renderDots();
        }

        function schedule(ms) {
            clearTimeout(timer);
            if (reduce || hovering || document.hidden) return;
            timer = setTimeout(function () {
                show(idx + 1);
                schedule(AUTO_MS);
            }, ms);
        }

        function go(i, manual) {
            show(i);
            schedule(manual ? MANUAL_MS : AUTO_MS);
        }

        prev.addEventListener('click', function () {
            go(idx - 1, true);
        });
        next.addEventListener('click', function () {
            go(idx + 1, true);
        });

        root.addEventListener('keydown', function (e) {
            if (e.key === 'ArrowLeft') {
                go(idx - 1, true);
            } else if (e.key === 'ArrowRight') {
                go(idx + 1, true);
            }
        });

        root.addEventListener('mouseenter', function () {
            hovering = true;
            clearTimeout(timer);
        });
        root.addEventListener('mouseleave', function () {
            hovering = false;
            schedule(AUTO_MS);
        });
        document.addEventListener('visibilitychange', function () {
            document.hidden ? clearTimeout(timer) : schedule(AUTO_MS);
        });

        // swipe on touch screens
        var startX = null;
        root.addEventListener('touchstart', function (e) {
            startX = e.touches[0].clientX;
        }, {passive: true});
        root.addEventListener('touchend', function (e) {
            if (startX === null) return;
            var dx = e.changedTouches[0].clientX - startX;
            startX = null;
            if (Math.abs(dx) > 40) go(idx + (dx < 0 ? 1 : -1), true);
        }, {passive: true});

        show(0);
        schedule(AUTO_MS);
    }

    document.querySelectorAll('[data-carousel]').forEach(init);
})();
