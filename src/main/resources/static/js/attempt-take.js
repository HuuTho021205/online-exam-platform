document.addEventListener('DOMContentLoaded', function () {
    const form = document.getElementById('attemptForm');
    if (!form) {
        return;
    }

    const countdownEl = form.querySelector('[data-countdown]');
    const answeredCountEl = form.querySelector('[data-answered-count]');
    const totalCountEl = form.querySelector('[data-total-count]');
    const submitButton = form.querySelector('[data-submit-attempt]');
    const gridButtons = Array.from(form.querySelectorAll('[data-question-target]'));
    const questionCards = Array.from(form.querySelectorAll('.attempt-question-card'));
    const modalElement = document.getElementById('submitAttemptModal');
    const modalMessage = modalElement ? modalElement.querySelector('[data-submit-message]') : null;
    const confirmSubmitButton = modalElement ? modalElement.querySelector('[data-confirm-submit]') : null;
    const submitModal = window.bootstrap && modalElement
        ? window.bootstrap.Modal.getOrCreateInstance(modalElement)
        : null;

    const answersUrl = form.getAttribute('data-answers-url');
    const countdownUrl = form.getAttribute('data-countdown-url');
    const submittedUrl = form.getAttribute('data-submitted-url');
    const csrfToken = form.getAttribute('data-csrf-token');
    const csrfHeader = form.getAttribute('data-csrf-header');

    const SYNC_INTERVAL_MS = 45000;
    const SAVE_DEBOUNCE_MS = 500;
    const REQUEST_TIMEOUT_MS = 12000;

    let attemptStatus = (form.getAttribute('data-attempt-status') || 'IN_PROGRESS').trim();
    let attemptLocked = false;
    let submitted = false;
    let autoSubmitted = false;
    let redirectingToSubmitted = false;

    const gridButtonByQuestionId = new Map();
    gridButtons.forEach(function (button) {
        gridButtonByQuestionId.set(button.getAttribute('data-question-id'), button);
    });

    const questionCardByQuestionId = new Map();
    questionCards.forEach(function (card) {
        questionCardByQuestionId.set(card.getAttribute('data-question-id'), card);
    });

    function normalizeChoiceId(value) {
        if (value === null || value === undefined || value === '') {
            return null;
        }
        return String(value);
    }

    function selectedRadio(card) {
        return card.querySelector('input[type="radio"]:checked');
    }

    function selectedChoiceId(card) {
        const radio = selectedRadio(card);
        return radio ? normalizeChoiceId(radio.value) : null;
    }

    function questionIdOf(card) {
        return card.getAttribute('data-question-id');
    }

    function isAnswered(card) {
        return Boolean(selectedRadio(card));
    }

    const saveStates = new Map();
    questionCards.forEach(function (card) {
        const questionId = questionIdOf(card);
        const initialChoiceId = selectedChoiceId(card);
        const statusEl = card.querySelector('[data-save-status]');
        const retryButton = card.querySelector('[data-retry-save]');
        if (initialChoiceId !== null && statusEl) {
            statusEl.classList.add('is-saved');
        }
        saveStates.set(questionId, {
            desiredChoiceId: initialChoiceId,
            savedChoiceId: initialChoiceId,
            debounceTimer: null,
            inFlight: false,
            needsResend: false,
            requestSeq: 0,
            statusEl: statusEl,
            retryButton: retryButton
        });
    });

    function setSaveStatus(state, kind, text, detail) {
        if (state.statusEl) {
            state.statusEl.textContent = text;
            state.statusEl.classList.remove('is-saving', 'is-saved', 'is-error');
            if (kind) {
                state.statusEl.classList.add('is-' + kind);
            }
            if (detail) {
                state.statusEl.setAttribute('title', detail);
            } else {
                state.statusEl.removeAttribute('title');
            }
        }
        if (state.retryButton) {
            state.retryButton.hidden = kind !== 'error';
        }
    }

    function clearDebounceTimer(state) {
        if (state.debounceTimer !== null) {
            window.clearTimeout(state.debounceTimer);
            state.debounceTimer = null;
        }
    }

    function sendSave(questionId) {
        const state = saveStates.get(questionId);
        if (!state || attemptLocked || submitted) {
            return;
        }
        if (state.inFlight) {
            state.needsResend = true;
            return;
        }
        clearDebounceTimer(state);
        if (!answersUrl) {
            setSaveStatus(state, 'error', 'Lỗi lưu', 'Thiếu địa chỉ lưu đáp án');
            return;
        }

        const sentChoiceId = state.desiredChoiceId;
        const seq = ++state.requestSeq;
        state.inFlight = true;
        state.needsResend = false;
        setSaveStatus(state, 'saving', 'Đang lưu...');

        const headers = {
            'Accept': 'application/json',
            'Content-Type': 'application/json'
        };
        if (csrfHeader && csrfToken) {
            headers[csrfHeader] = csrfToken;
        }
        const payload = {
            questionId: Number(questionId),
            choiceId: sentChoiceId === null ? null : Number(sentChoiceId)
        };
        const controller = typeof AbortController === 'function' ? new AbortController() : null;
        let timeoutId = null;
        if (controller) {
            timeoutId = window.setTimeout(function () {
                controller.abort();
            }, REQUEST_TIMEOUT_MS);
        }

        let succeeded = false;
        fetch(answersUrl, {
            method: 'POST',
            credentials: 'same-origin',
            headers: headers,
            body: JSON.stringify(payload),
            signal: controller ? controller.signal : undefined
        }).then(function (response) {
            if (!response.ok) {
                return response.json().catch(function () {
                    return null;
                }).then(function (body) {
                    const error = new Error(body && body.message ? body.message : 'Không thể lưu đáp án');
                    error.code = body && body.code ? body.code : null;
                    error.status = response.status;
                    throw error;
                });
            }
            return response.json();
        }).then(function (body) {
            if (seq !== state.requestSeq) {
                return;
            }
            if (attemptLocked || submitted) {
                return;
            }
            if (!body || normalizeChoiceId(body.questionId) !== normalizeChoiceId(questionId)) {
                throw new Error('Phản hồi từ máy chủ không hợp lệ');
            }
            state.savedChoiceId = sentChoiceId;
            succeeded = true;
            if (state.desiredChoiceId === sentChoiceId) {
                setSaveStatus(state, 'saved', 'Đã lưu');
            } else {
                state.needsResend = true;
            }
        }).catch(function (error) {
            if (seq !== state.requestSeq) {
                return;
            }
            if (attemptLocked || submitted) {
                return;
            }
            state.needsResend = false;
            setSaveStatus(state, 'error', 'Lỗi lưu', error && error.message ? error.message : 'Không thể lưu đáp án');
        }).finally(function () {
            if (timeoutId !== null) {
                window.clearTimeout(timeoutId);
            }
            if (seq !== state.requestSeq) {
                return;
            }
            state.inFlight = false;
            if (succeeded && state.needsResend && !attemptLocked && !submitted) {
                state.needsResend = false;
                sendSave(questionId);
            }
        });
    }

    function scheduleSave(questionId, choiceId, immediate) {
        const state = saveStates.get(questionId);
        if (!state || attemptLocked || submitted) {
            return;
        }
        state.desiredChoiceId = normalizeChoiceId(choiceId);
        clearDebounceTimer(state);
        setSaveStatus(state, 'saving', 'Đang lưu...');
        if (immediate) {
            sendSave(questionId);
            return;
        }
        state.debounceTimer = window.setTimeout(function () {
            state.debounceTimer = null;
            sendSave(questionId);
        }, SAVE_DEBOUNCE_MS);
    }

    function updateProgress() {
        let answered = 0;
        questionCards.forEach(function (card) {
            const done = isAnswered(card);
            if (done) {
                answered += 1;
            }
            const button = gridButtonByQuestionId.get(questionIdOf(card));
            if (button) {
                button.classList.toggle('is-answered', done);
                button.classList.toggle('is-unanswered', !done);
                button.setAttribute(
                    'aria-label',
                    'Câu ' + button.textContent.trim() + (done ? ', đã làm' : ', chưa làm')
                );
            }
        });
        if (answeredCountEl) {
            answeredCountEl.textContent = String(answered);
        }
        if (totalCountEl) {
            totalCountEl.textContent = String(questionCards.length);
        }
    }

    function scrollToQuestion(questionId) {
        const card = questionCardByQuestionId.get(questionId);
        if (!card) {
            return;
        }
        const toolbar = form.querySelector('[data-attempt-toolbar]');
        const toolbarHeight = toolbar ? toolbar.offsetHeight : 0;
        const top = card.getBoundingClientRect().top + window.scrollY - toolbarHeight - 16;
        window.scrollTo({ top: Math.max(top, 0), behavior: 'smooth' });
    }

    function unansweredCount() {
        return questionCards.filter(function (card) {
            return !isAnswered(card);
        }).length;
    }

    function buildSubmitMessage() {
        const unanswered = unansweredCount();
        if (unanswered > 0) {
            return 'Bạn còn ' + unanswered + ' câu chưa làm. Bạn có chắc chắn muốn nộp bài không?';
        }
        return 'Bạn đã hoàn thành tất cả ' + questionCards.length + ' câu. Bạn có chắc chắn muốn nộp bài không?';
    }

    function clearAllDebounceTimers() {
        saveStates.forEach(function (state) {
            clearDebounceTimer(state);
        });
    }

    function lockInputs() {
        form.querySelectorAll('input[type="radio"]').forEach(function (input) {
            input.disabled = true;
        });
        if (submitButton) {
            submitButton.disabled = true;
        }
        saveStates.forEach(function (state) {
            if (state.retryButton) {
                state.retryButton.disabled = true;
            }
        });
    }

    function submitAttemptForm() {
        if (typeof form.submit === 'function') {
            form.submit();
            return;
        }
        if (typeof form.requestSubmit === 'function') {
            form.requestSubmit();
        }
    }

    function redirectToSubmitted() {
        if (!submittedUrl || redirectingToSubmitted) {
            return;
        }
        redirectingToSubmitted = true;
        if (window.location && typeof window.location.assign === 'function') {
            window.location.assign(submittedUrl);
        } else if (window.location) {
            window.location.href = submittedUrl;
        }
    }

    function performSubmit(auto) {
        if (submitted) {
            return;
        }
        submitted = true;
        attemptLocked = true;
        stopCountdown();
        stopSync();
        clearAllDebounceTimers();
        lockInputs();
        if (submitModal && modalElement.classList.contains('show')) {
            submitModal.hide();
        }
        form.dispatchEvent(new CustomEvent('attempt:submit-confirmed', {
            bubbles: true,
            detail: { auto: auto }
        }));
        submitAttemptForm();
    }

    function triggerAutoSubmit() {
        if (submitted || autoSubmitted || attemptStatus !== 'IN_PROGRESS') {
            return;
        }
        autoSubmitted = true;
        performSubmit(true);
    }

    // Countdown, part 1: count down from the remaining seconds calculated by the server.
    function parseNonNegativeSeconds(value) {
        const parsed = Number(value);
        if (!Number.isFinite(parsed)) {
            return 0;
        }
        return Math.max(0, Math.floor(parsed));
    }

    function monotonicNow() {
        if (window.performance && typeof window.performance.now === 'function') {
            return window.performance.now();
        }
        return Date.now();
    }

    function formatCountdown(totalSeconds) {
        const safeSeconds = Math.max(0, Math.floor(totalSeconds));
        const hours = Math.floor(safeSeconds / 3600);
        const minutes = Math.floor((safeSeconds % 3600) / 60);
        const seconds = safeSeconds % 60;
        return [hours, minutes, seconds]
            .map(function (value) {
                return String(value).padStart(2, '0');
            })
            .join(':');
    }

    let baseRemainingSeconds = parseNonNegativeSeconds(form.getAttribute('data-remaining-seconds'));
    let baseAt = monotonicNow();
    let countdownTimerId = null;
    let syncTimerId = null;
    let syncInFlight = false;
    let syncRequestSeq = 0;
    let syncAbortController = null;

    function currentRemainingSeconds() {
        if (attemptStatus === 'SUBMITTED') {
            return 0;
        }
        const elapsedSeconds = Math.floor((monotonicNow() - baseAt) / 1000);
        return Math.max(0, baseRemainingSeconds - elapsedSeconds);
    }

    function renderCountdown(remainingSeconds) {
        const safeSeconds = Math.max(0, Math.floor(remainingSeconds));
        if (countdownEl) {
            countdownEl.textContent = formatCountdown(safeSeconds);
            countdownEl.classList.toggle('is-expired', safeSeconds <= 0);
            countdownEl.classList.toggle('is-urgent', safeSeconds > 0 && safeSeconds <= 300);
        }
    }

    function stopCountdown() {
        if (countdownTimerId !== null) {
            window.clearInterval(countdownTimerId);
            countdownTimerId = null;
        }
    }

    function tickCountdown() {
        if (attemptStatus === 'SUBMITTED') {
            renderCountdown(0);
            stopCountdown();
            return;
        }
        const remaining = currentRemainingSeconds();
        renderCountdown(remaining);
        if (remaining <= 0) {
            stopCountdown();
            if (attemptStatus === 'IN_PROGRESS' && !submitted && !autoSubmitted) {
                triggerAutoSubmit();
            }
        }
    }

    function startCountdown() {
        if (attemptStatus === 'SUBMITTED') {
            renderCountdown(0);
            return;
        }
        tickCountdown();
        if (!submitted && !autoSubmitted && countdownTimerId === null) {
            countdownTimerId = window.setInterval(tickCountdown, 1000);
        }
    }

    // Countdown, part 2: periodically correct the remaining time from the server.
    // On network failure, keep counting down with the last known values.
    function stopSync() {
        if (syncTimerId !== null) {
            window.clearInterval(syncTimerId);
            syncTimerId = null;
        }
        if (syncAbortController) {
            syncAbortController.abort();
            syncAbortController = null;
        }
        syncInFlight = false;
    }

    function applyServerRemaining(data) {
        if (!data || typeof data.remainingSeconds !== 'number' || !Number.isFinite(data.remainingSeconds)) {
            return;
        }
        const status = typeof data.status === 'string' ? data.status : attemptStatus;
        if (status === 'SUBMITTED') {
            attemptStatus = 'SUBMITTED';
            attemptLocked = true;
            baseRemainingSeconds = 0;
            baseAt = monotonicNow();
            renderCountdown(0);
            stopCountdown();
            stopSync();
            clearAllDebounceTimers();
            lockInputs();
            redirectToSubmitted();
            return;
        }
        attemptStatus = status;
        baseRemainingSeconds = Math.max(0, Math.floor(data.remainingSeconds));
        baseAt = monotonicNow();
        renderCountdown(baseRemainingSeconds);
        if (baseRemainingSeconds <= 0) {
            stopCountdown();
            if (attemptStatus === 'IN_PROGRESS' && !submitted && !autoSubmitted) {
                triggerAutoSubmit();
            }
        } else if (!submitted && !autoSubmitted && countdownTimerId === null) {
            countdownTimerId = window.setInterval(tickCountdown, 1000);
        }
    }

    function syncRemainingTime() {
        if (!countdownUrl || attemptStatus === 'SUBMITTED' || attemptLocked || submitted || syncInFlight) {
            return;
        }
        if (typeof fetch !== 'function') {
            return;
        }
        syncInFlight = true;
        const seq = ++syncRequestSeq;
        const controller = typeof AbortController === 'function' ? new AbortController() : null;
        syncAbortController = controller;
        let timeoutId = null;
        if (controller) {
            timeoutId = window.setTimeout(function () {
                controller.abort();
            }, REQUEST_TIMEOUT_MS);
        }
        const options = {
            cache: 'no-store',
            credentials: 'same-origin',
            headers: { 'Accept': 'application/json' }
        };
        if (controller) {
            options.signal = controller.signal;
        }

        fetch(countdownUrl, options).then(function (response) {
            if (!response.ok) {
                throw new Error('Không thể đồng bộ thời gian còn lại');
            }
            return response.json();
        }).then(function (data) {
            if (seq !== syncRequestSeq || attemptLocked || submitted) {
                return;
            }
            applyServerRemaining(data);
        }).catch(function () {
            // Ignore sync errors so the local countdown keeps running.
        }).finally(function () {
            if (timeoutId !== null) {
                window.clearTimeout(timeoutId);
            }
            if (seq === syncRequestSeq) {
                syncInFlight = false;
                if (syncAbortController === controller) {
                    syncAbortController = null;
                }
            }
        });
    }

    function startSync() {
        if (!countdownUrl || attemptStatus === 'SUBMITTED' || attemptLocked || submitted) {
            return;
        }
        if (syncTimerId === null && typeof fetch === 'function') {
            syncTimerId = window.setInterval(syncRemainingTime, SYNC_INTERVAL_MS);
        }
    }

    form.addEventListener('click', function (event) {
        const radio = event.target.closest ? event.target.closest('input[type="radio"]') : null;
        if (!radio) {
            return;
        }
        if (attemptLocked || submitted) {
            event.preventDefault();
            return;
        }
        const card = radio.closest('.attempt-question-card');
        if (!card) {
            return;
        }
        const questionId = questionIdOf(card);
        const state = saveStates.get(questionId);
        if (!state) {
            return;
        }
        const radioChoiceId = normalizeChoiceId(radio.value);
        if (state.desiredChoiceId === radioChoiceId) {
            event.preventDefault();
            window.setTimeout(function () {
                radio.checked = false;
                state.desiredChoiceId = null;
                updateProgress();
                scheduleSave(questionId, null, false);
            }, 0);
        }
    });

    form.addEventListener('change', function (event) {
        const radio = event.target.closest ? event.target.closest('input[type="radio"]') : null;
        if (!radio) {
            return;
        }
        const card = radio.closest('.attempt-question-card');
        if (!card) {
            return;
        }
        const questionId = questionIdOf(card);
        const choiceId = normalizeChoiceId(radio.value);
        updateProgress();
        scheduleSave(questionId, choiceId, false);
    });

    gridButtons.forEach(function (button) {
        button.addEventListener('click', function () {
            scrollToQuestion(button.getAttribute('data-question-id'));
        });
    });

    saveStates.forEach(function (state, questionId) {
        if (state.retryButton) {
            state.retryButton.addEventListener('click', function () {
                if (attemptLocked || submitted) {
                    return;
                }
                clearDebounceTimer(state);
                sendSave(questionId);
            });
        }
    });

    form.addEventListener('submit', function (event) {
        event.preventDefault();
        if (submitted || attemptLocked) {
            return;
        }
        const message = buildSubmitMessage();
        if (modalMessage) {
            modalMessage.textContent = message;
        }
        if (submitModal) {
            submitModal.show();
        } else if (window.confirm(message)) {
            performSubmit(false);
        }
    });

    if (confirmSubmitButton) {
        confirmSubmitButton.addEventListener('click', function () {
            if (submitted || attemptLocked) {
                return;
            }
            if (submitModal) {
                submitModal.hide();
            }
            performSubmit(false);
        });
    }

    document.addEventListener('visibilitychange', function () {
        if (document.visibilityState === 'visible') {
            syncRemainingTime();
        }
    });

    window.addEventListener('online', function () {
        syncRemainingTime();
    });

    updateProgress();
    if (attemptStatus === 'SUBMITTED') {
        attemptLocked = true;
        renderCountdown(0);
        lockInputs();
        redirectToSubmitted();
    } else {
        startCountdown();
        startSync();
    }
});
