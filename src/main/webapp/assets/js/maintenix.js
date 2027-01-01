(function () {
    // The few texts written by this script. The page says which language it is in.
    var french = {
        'Each photo must be 10 MB at most': 'Chaque photo doit peser 10 Mo au maximum',
        ' photos chosen': ' photos choisies',
        'Looking at past repairs…': 'Je regarde les réparations passées…',
        'Open notification center': 'Ouvrir les notifications',
        'Dismiss notification': 'Fermer la notification',
        'Done': 'C’est fait',
        'Please check this': 'À vérifier',
        'View intervention': 'Voir l’intervention',
        'Open request': 'Ouvrir la demande',
        'New notification': 'Nouvelle notification',
        ' unread notifications': ' notifications non lues',
        '%': '\u00a0%'
    };
    function t(text) {
        return document.documentElement.lang === 'fr' && french[text] || text;
    }

    document.addEventListener('submit', function (e) {
        var msg = e.target.getAttribute && e.target.getAttribute('data-confirm');
        if (msg && !window.confirm(msg)) {
            e.preventDefault();
        }
    });

    function toggleSidebar(open) {
        var sidebar = document.getElementById('sidebar');
        var button = document.querySelector('.menu-btn');
        if (!sidebar || !button) {
            return;
        }
        var isOpen = sidebar.classList.toggle('open', open);
        button.setAttribute('aria-expanded', String(isOpen));
        if (isOpen) {
            sidebar.querySelector('nav a').focus();
        } else {
            button.focus();
        }
    }

    document.addEventListener('click', function (e) {
        if (e.target.closest && e.target.closest('[data-toggle-sidebar]')) {
            toggleSidebar();
        }
    });
    document.addEventListener('keydown', function (e) {
        var sidebar = document.getElementById('sidebar');
        if (e.key === 'Escape' && sidebar && sidebar.classList.contains('open')) {
            toggleSidebar(false);
        }
    });

    // On phones, table rows are shown as labelled blocks. The labels come from the column titles.
    document.querySelectorAll('.table').forEach(function (table) {
        var titles = Array.prototype.map.call(table.querySelectorAll('thead th'), function (th) {
            return th.textContent.trim();
        });
        table.querySelectorAll('tbody tr').forEach(function (row) {
            Array.prototype.forEach.call(row.cells, function (cell, index) {
                cell.setAttribute('data-label', titles[index] || '');
                if (cell.childNodes.length > 1 && !cell.classList.contains('actions')) {
                    cell.classList.add('cell-text');
                }
            });
        });
        table.classList.add('table-stack');
    });

    // Choosing a machine shows its picture, so nobody reports a problem on the wrong one.
    document.querySelectorAll('[data-picture-choice]').forEach(function (select) {
        var picture = document.getElementById(select.getAttribute('data-picture-choice'));
        function show() {
            var path = select.options[select.selectedIndex].getAttribute('data-picture');
            picture.hidden = !path;
            if (path) {
                picture.src = path;
            }
        }
        select.addEventListener('change', show);
        show();
    });

    document.querySelectorAll('[data-photo-input]').forEach(function (input) {
        var label = input.parentNode.querySelector('span');
        var text = label.textContent;
        var preview = document.querySelector('[data-photo-preview]');
        input.addEventListener('change', function () {
            var files = Array.prototype.slice.call(input.files);
            var large = files.some(function (file) { return file.size > 10 * 1024 * 1024; });
            input.setCustomValidity(large ? t('Each photo must be 10 MB at most') : '');
            label.textContent = files.length === 0 ? text : files.length === 1 ? files[0].name : files.length + t(' photos chosen');
            if (preview && files.length === 1) {
                preview.src = URL.createObjectURL(files[0]);
            }
            if (large) {
                input.reportValidity();
            }
        });
    });

    document.querySelectorAll('[data-range-output]').forEach(function (range) {
        range.addEventListener('input', function () {
            document.getElementById(range.getAttribute('data-range-output')).textContent = range.value + t('%');
        });
    });

    // Repair report: a known repair needs no new explanation.
    var repair = document.querySelector('[data-repair-choice]');
    if (repair) {
        var explanation = document.querySelector('[data-new-repair]');
        var fields = explanation.querySelectorAll('[required]');
        var update = function () {
            explanation.hidden = repair.value !== '';
            fields.forEach(function (field) { field.required = repair.value === ''; });
        };
        repair.addEventListener('change', update);
        update();
        document.addEventListener('click', function (e) {
            var link = e.target.closest('[data-use-solution]');
            if (link) {
                repair.value = link.getAttribute('data-use-solution');
                update();
                document.getElementById('result').focus({preventScroll: true});
            }
        });
    }

    // Ticked steps stay ticked on this device, even after the page reloads.
    function rememberSteps() {
        document.querySelectorAll('[data-steps]').forEach(function (list) {
            var key = 'maintenix-steps-' + list.getAttribute('data-steps');
            var boxes = list.querySelectorAll('input');
            var done = (window.localStorage.getItem(key) || '').split(',');
            boxes.forEach(function (box, index) {
                box.checked = done.indexOf(String(index)) >= 0;
                box.addEventListener('change', function () {
                    window.localStorage.setItem(key, Array.prototype.map.call(boxes, function (b, n) {
                        return b.checked ? n : '';
                    }).filter(String).join(','));
                });
            });
        });
    }
    rememberSteps();

    // Repair assistant: the answer appears in place. Without JavaScript the same forms reload the page.
    function showLastLine() {
        var lines = document.querySelector('[data-chat-lines]');
        if (lines) {
            lines.scrollTop = lines.scrollHeight;
        }
    }
    function addLine(kind, text) {
        var line = document.createElement('li');
        var words = document.createElement('p');
        line.className = kind;
        words.textContent = text;
        line.appendChild(words);
        document.querySelector('[data-chat-lines]').appendChild(line);
        showLastLine();
    }
    showLastLine();
    document.addEventListener('submit', function (e) {
        if (!e.target.matches('[data-chat]')) {
            return;
        }
        e.preventDefault();
        var panel = document.getElementById('assistant');
        if (panel.getAttribute('aria-busy') === 'true') {
            return;
        }
        var data = new URLSearchParams(new FormData(e.target));
        if (e.submitter && e.submitter.name) {
            data.set(e.submitter.name, e.submitter.value);
        }
        panel.setAttribute('aria-busy', 'true');
        addLine('mine', data.get('message'));
        addLine('theirs waiting', t('Looking at past repairs…'));
        fetch(e.target.action, {method: 'POST', body: data, credentials: 'same-origin'}).then(function (response) {
            return response.ok ? response.text() : Promise.reject(new Error(String(response.status)));
        }).then(function (html) {
            var fresh = new DOMParser().parseFromString(html, 'text/html').getElementById('assistant');
            if (!fresh) {
                throw new Error('No answer');
            }
            panel.replaceWith(document.importNode(fresh, true));
            rememberSteps();
            showLastLine();
            document.getElementById('message').focus({preventScroll: true});
        }).catch(function () {
            window.location.reload(); // signed out or refused: the page explains why
        });
    });

    function createIcon(name) {
        var ns = 'http://www.w3.org/2000/svg';
        var svg = document.createElementNS(ns, 'svg');
        var use = document.createElementNS(ns, 'use');
        svg.setAttribute('class', 'icon icon-sm');
        use.setAttribute('href', '#i-' + name);
        svg.appendChild(use);
        return svg;
    }

    var stack = document.getElementById('toast-stack');
    if (!stack) {
        return;
    }

    function dismissToast(toast) {
        if (toast.classList.contains('is-leaving')) {
            return;
        }
        window.clearTimeout(toast.dismissTimer);
        toast.classList.add('is-leaving');
        window.setTimeout(function () {
            if (toast.parentNode) {
                toast.parentNode.removeChild(toast);
            }
        }, 240);
    }

    function showToast(kind, title, message, linkUrl, duration, linkText) {
        var toast = document.createElement('article');
        toast.className = 'toast toast-' + kind;
        toast.setAttribute('role', kind === 'error' ? 'alert' : 'status');
        toast.style.setProperty('--toast-duration', duration + 'ms');

        var icon = document.createElement('span');
        icon.className = 'toast-icon';
        icon.setAttribute('aria-hidden', 'true');
        icon.appendChild(createIcon(kind === 'success' ? 'check' : (kind === 'error' ? 'alert' : 'bell')));

        var copy = document.createElement('div');
        copy.className = 'toast-copy';
        var heading = document.createElement('strong');
        heading.textContent = title;
        copy.appendChild(heading);

        if (message) {
            var detail = document.createElement('p');
            detail.textContent = message;
            copy.appendChild(detail);
        }

        if (linkUrl) {
            var action = document.createElement('a');
            action.className = 'toast-action';
            action.href = linkUrl;
            action.textContent = linkText || t('Open notification center');
            copy.appendChild(action);
        }

        var close = document.createElement('button');
        close.className = 'toast-close';
        close.type = 'button';
        close.setAttribute('aria-label', t('Dismiss notification'));
        close.textContent = '×';
        close.addEventListener('click', function () {
            dismissToast(toast);
        });

        var progress = document.createElement('div');
        progress.className = 'toast-progress';
        progress.setAttribute('aria-hidden', 'true');
        progress.appendChild(document.createElement('span'));

        toast.appendChild(icon);
        toast.appendChild(copy);
        toast.appendChild(close);
        toast.appendChild(progress);
        stack.appendChild(toast);
        toast.dismissTimer = window.setTimeout(function () {
            dismissToast(toast);
        }, duration);
    }

    document.querySelectorAll('.alert[data-toast-kind]').forEach(function (alert) {
        var kind = alert.getAttribute('data-toast-kind');
        showToast(kind, t(kind === 'success' ? 'Done' : 'Please check this'), alert.textContent.trim(), null,
            kind === 'error' ? 9000 : 6500, null);
        alert.parentNode.removeChild(alert);
    });

    var initialCursor = Number(stack.getAttribute('data-initial-cursor'));
    if (!Number.isSafeInteger(initialCursor) || initialCursor < 0) {
        initialCursor = 0;
    }
    var cursor = initialCursor;
    var storageKey = 'maintenix.notificationCursor.' + stack.getAttribute('data-user-id');
    try {
        var storedCursor = window.localStorage.getItem(storageKey);
        if (storedCursor !== null) {
            var parsedCursor = Number(storedCursor);
            if (Number.isSafeInteger(parsedCursor) && parsedCursor >= 0) {
                cursor = parsedCursor;
            }
        } else {
            window.localStorage.setItem(storageKey, String(cursor));
        }
    } catch (error) {
        console.error('Notification cursor storage is unavailable.', error);
    }

    var polling = false;
    var lastPollErrorAt = 0;
    function pollNotifications() {
        if (polling || document.hidden) {
            return;
        }
        polling = true;
        fetch(stack.getAttribute('data-poll-url') + '?afterId=' + encodeURIComponent(cursor), {
            credentials: 'same-origin',
            cache: 'no-store',
            headers: { Accept: 'application/json' }
        }).then(function (response) {
            if (!response.ok) {
                throw new Error('Notification update request failed with HTTP ' + response.status);
            }
            if (!(response.headers.get('Content-Type') || '').toLowerCase().includes('application/json')) {
                throw new Error('Notification update endpoint returned a non-JSON response.');
            }
            return response.json();
        }).then(function (data) {
            if (!data || !Array.isArray(data.items)) {
                throw new Error('Notification update response has an invalid shape.');
            }
            data.items.forEach(function (item) {
                var id = Number(item.id);
                if (Number.isSafeInteger(id) && id > cursor) {
                    var targetPath = item.targetPath;
                    var validTarget = typeof targetPath === 'string'
                        && /^\/(?:requests|interventions)\/view\?id=[1-9][0-9]*$/.test(targetPath);
                    var targetUrl = validTarget
                        ? stack.getAttribute('data-context-path') + targetPath
                        : stack.getAttribute('data-notifications-url');
                    var linkText = validTarget
                        ? (targetPath.indexOf('/interventions/') === 0 ? t('View intervention') : t('Open request'))
                        : t('Open notification center');
                    showToast('notification', item.title || t('New notification'), item.message || '',
                        targetUrl, 9000, linkText);
                    cursor = id;
                }
            });
            var unreadCount = Number(data.unreadCount);
            if (Number.isSafeInteger(unreadCount) && unreadCount >= 0) {
                var badge = document.querySelector('[data-notification-count]');
                if (badge) {
                    badge.textContent = String(unreadCount);
                    badge.hidden = unreadCount === 0;
                    badge.setAttribute('aria-label', unreadCount + t(' unread notifications'));
                }
            }
            try {
                window.localStorage.setItem(storageKey, String(cursor));
            } catch (error) {
                console.error('Notification cursor could not be saved.', error);
            }
        }).catch(function (error) {
            if (Date.now() - lastPollErrorAt > 30000) {
                console.error('Could not check for new notifications.', error);
                lastPollErrorAt = Date.now();
            }
        }).finally(function () {
            polling = false;
        });
    }

    pollNotifications();
    window.setInterval(pollNotifications, 5000);
    document.addEventListener('visibilitychange', function () {
        if (!document.hidden) {
            pollNotifications();
        }
    });
})();
