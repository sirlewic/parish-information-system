/* Notice reading view. Markup: templates/notices/board.html. Look: components.css, section 9.
   A notice card shows a short preview (the body is cut after a few lines by CSS). When the text is cut,
   the card gets a "Read full notice" button. It opens the notice in a centred reading panel (a native <dialog>):
   the panel grows out of the card, the page behind is dimmed, Esc / the cross / a click outside closes it.
   Without JavaScript the cards simply show the cut preview. */
(function () {
    'use strict';

    var cards = Array.prototype.slice.call(document.querySelectorAll('[data-notice]'));
    if (!cards.length || typeof HTMLDialogElement === 'undefined') return;

    // one shared panel, filled from the card that was opened
    var dlg = document.createElement('dialog');
    dlg.className = 'notice-dialog';
    dlg.innerHTML =
        '<button type="button" class="notice-dialog__close" aria-label="Close notice">' +
        '<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2.2" ' +
        'stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg></button>' +
        '<div class="notice-dialog__scroll"></div>';
    document.body.appendChild(dlg);
    var scroller = dlg.querySelector('.notice-dialog__scroll');

    function open(card) {
        scroller.textContent = '';
        ['.notice-head', '.notice-body', '.notice-thumb'].forEach(function (sel) {
            var part = card.querySelector(sel);
            if (part) scroller.appendChild(part.cloneNode(true));
        });
        var links = card.querySelectorAll('.notice-foot a');
        if (links.length) {
            var foot = document.createElement('div');
            foot.className = 'notice-foot';
            links.forEach(function (a) {
                foot.appendChild(a.cloneNode(true));
            });
            scroller.appendChild(foot);
        }
        var title = card.querySelector('.notice-title');
        dlg.setAttribute('aria-label', title ? title.textContent : 'Notice');

        // the panel starts at the card's position and grows to the centre (see CSS @starting-style)
        var r = card.getBoundingClientRect();
        dlg.style.setProperty('--from-x', Math.round(r.left + r.width / 2 - window.innerWidth / 2) + 'px');
        dlg.style.setProperty('--from-y', Math.round(r.top + r.height / 2 - window.innerHeight / 2) + 'px');

        scroller.scrollTop = 0;
        dlg.showModal();
    }

    dlg.querySelector('.notice-dialog__close').addEventListener('click', function () {
        dlg.close();
    });
    dlg.addEventListener('click', function (e) {
        if (e.target === dlg) dlg.close();      // a click on the dimmed area
    });

    // add the button, and show it only where the preview is actually cut
    cards.forEach(function (card) {
        var body = card.querySelector('.notice-body');
        if (!body) return;

        var foot = card.querySelector('.notice-foot');
        if (!foot) {
            foot = document.createElement('div');
            foot.className = 'notice-foot';
            card.appendChild(foot);
        }
        var btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'btn btn--sm notice-more';
        btn.textContent = 'Read full notice';
        foot.insertBefore(btn, foot.firstChild);
        btn.addEventListener('click', function () {
            open(card);
        });
        card.addEventListener('click', function (e) {
            if (card.classList.contains('is-clamped') && !e.target.closest('a, button')) open(card);
        });

        card._more = btn;
        card._body = body;
        card._foot = foot;
    });

    function measure() {
        cards.forEach(function (card) {
            if (!card._body) return;
            var clamped = card._body.scrollHeight > card._body.clientHeight + 1;
            card.classList.toggle('is-clamped', clamped);
            card._more.hidden = !clamped;
            card._foot.hidden = !clamped && !card._foot.querySelector('a');
        });
    }

    measure();
    if (document.fonts && document.fonts.ready) document.fonts.ready.then(measure);
    var t;
    window.addEventListener('resize', function () {
        clearTimeout(t);
        t = setTimeout(measure, 120);
    });
})();
