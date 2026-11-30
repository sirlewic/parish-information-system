/* Sign-in and sign-up share one card. The coloured blade slides between them (CSS reacts to data-mode).
   No network calls here: both forms are ordinary POSTs handled by Spring. */
(function () {
    var card = document.getElementById('auth');
    if (!card) return;

    var panes = {
        signin: card.querySelector('.auth-pane--signin'),
        signup: card.querySelector('.auth-pane--signup')
    };

    function setMode(next, push) {
        var other = next === 'signin' ? 'signup' : 'signin';
        card.dataset.mode = next;
        panes[other].inert = true;      // the hidden form cannot be tabbed into
        panes[next].inert = false;
        document.title = (next === 'signin' ? 'Sign in' : 'Create account') + ' · Parish IS';
        if (push && window.history && history.replaceState) {
            history.replaceState(null, '', next === 'signin' ? '/login' : '/register');
        }
    }

    setMode(card.dataset.mode || 'signin', false);

    card.querySelectorAll('[data-go]').forEach(function (b) {
        b.addEventListener('click', function (e) {
            e.preventDefault();
            setMode(b.dataset.go, true);
        });
    });

    // show / hide password
    card.querySelectorAll('.eye').forEach(function (btn) {
        btn.addEventListener('click', function () {
            var input = btn.parentElement.querySelector('input');
            var show = input.type === 'password';
            input.type = show ? 'text' : 'password';
            btn.setAttribute('aria-pressed', String(show));
            btn.setAttribute('aria-label', show ? 'Hide password' : 'Show password');
        });
    });

    // Live password checklist. Hints only: the server (PasswordPolicy.java) makes the real decision.
    var pw = document.getElementById('su-pass');
    var rules = document.getElementById('pw-rules');
    var meter = document.getElementById('pw-meter');
    if (pw && rules && meter) {
        var COMMON = ['password', 'passw0rd', 'qwerty', 'asdfgh', 'zxcvbn', 'letmein', 'welcome', 'iloveyou', 'admin', 'login',
            'abc123', '123456', '111111', '000000', 'church', 'parish', 'ackparish', 'anglican', 'jesus', 'godisgood', 'amen',
            'hallelujah', 'nairobi', 'kenya'];
        var nameIn = document.getElementById('su-name') || card.querySelector('[name=fullName]');
        var mailIn = document.getElementById('su-email') || card.querySelector('[name=email]');

        function runs(t) {
            var up = 1, down = 1, rep = 1;
            t = t.toLowerCase();
            for (var i = 1; i < t.length; i++) {
                var d = t.charCodeAt(i) - t.charCodeAt(i - 1);
                up = d === 1 ? up + 1 : 1;
                down = d === -1 ? down + 1 : 1;
                rep = d === 0 ? rep + 1 : 1;
                if (up >= 4 || down >= 4 || rep >= 4) return true;
            }
            return false;
        }

        function personal(low) {
            var m = mailIn ? mailIn.value.toLowerCase() : '';
            var local = m.indexOf('@') > 0 ? m.slice(0, m.indexOf('@')) : '';
            if (local.length >= 4 && low.indexOf(local) >= 0) return true;
            var parts = nameIn ? nameIn.value.toLowerCase().split(/\s+/) : [];
            return parts.some(function (p) {
                return p.length >= 4 && low.indexOf(p) >= 0;
            });
        }

        function evaluate() {
            var v = pw.value, low = v.toLowerCase();
            var ok = {
                len: v.length >= 12 && v.length <= 64,
                upper: /[A-Z]/.test(v),
                lower: /[a-z]/.test(v),
                digit: /[0-9]/.test(v),
                plain: v.length > 0 && !runs(v) && !personal(low) && !COMMON.some(function (c) {
                    return low.indexOf(c) >= 0;
                })
            };
            var met = 0;
            rules.querySelectorAll('li').forEach(function (li) {
                var pass = ok[li.dataset.rule];
                li.classList.toggle('met', !!pass);
                if (pass) met++;
            });
            var level = v.length === 0 ? 0 : met <= 2 ? 1 : met < 5 ? 2 : (v.length >= 16 ? 4 : 3);
            meter.dataset.level = String(level);
        }

        pw.addEventListener('input', evaluate);
        if (nameIn) nameIn.addEventListener('input', evaluate);
        if (mailIn) mailIn.addEventListener('input', evaluate);
        evaluate();
    }
})();
