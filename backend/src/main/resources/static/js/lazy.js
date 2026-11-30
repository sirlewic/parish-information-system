/* Lazy loading for dashboard blocks.
   Any element with data-lazy="/some/url" is filled with the HTML that URL returns,
   but only once it is close to being on screen (IntersectionObserver). The server decides
   what each URL may show, so nothing here is a security boundary. */
(function () {
    var blocks = document.querySelectorAll('[data-lazy]');
    if (!blocks.length) return;

    function load(el) {
        fetch(el.dataset.lazy, {credentials: 'same-origin', headers: {'X-Requested-With': 'fetch'}})
            .then(function (r) {
                if (r.redirected && r.url.indexOf('/login') >= 0) {
                    window.location.href = '/login';
                    return null;
                }  // session ended
                if (!r.ok) throw new Error('HTTP ' + r.status);
                return r.text();
            })
            .then(function (html) {
                if (html === null) return;
                el.innerHTML = html;
                el.removeAttribute('aria-busy');
            })
            .catch(function () {
                el.innerHTML = '<p class="lazy-error">Could not load this part. <button type="button" class="btn btn--ghost btn--sm">Try again</button></p>';
                el.querySelector('button').addEventListener('click', function () {
                    el.innerHTML = '<div class="skeleton"></div>';
                    load(el);
                });
            });
    }

    if (!('IntersectionObserver' in window)) {
        blocks.forEach(load);
        return;
    }
    var io = new IntersectionObserver(function (entries) {
        entries.forEach(function (e) {
            if (e.isIntersecting) {
                io.unobserve(e.target);
                load(e.target);
            }
        });
    }, {rootMargin: '200px'});
    blocks.forEach(function (b) {
        b.setAttribute('aria-busy', 'true');
        io.observe(b);
    });
})();
