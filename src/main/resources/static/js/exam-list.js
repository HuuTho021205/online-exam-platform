document.addEventListener('DOMContentLoaded', function () {
    const filterGroup = document.querySelector('.exam-filter');
    if (!filterGroup) {
        return;
    }

    const buttons = Array.from(filterGroup.querySelectorAll('[data-exam-filter]'));
    const rows = Array.from(document.querySelectorAll('.exam-row'));
    const emptyState = document.querySelector('[data-exam-filter-empty]');

    function applyFilter(status) {
        let visibleCount = 0;
        rows.forEach(function (row) {
            const matches = status === 'ALL' || row.getAttribute('data-status') === status;
            row.classList.toggle('is-hidden', !matches);
            if (matches) {
                visibleCount += 1;
            }
        });
        if (emptyState) {
            emptyState.hidden = visibleCount > 0;
        }
    }

    buttons.forEach(function (button) {
        button.addEventListener('click', function () {
            const status = button.getAttribute('data-exam-filter');
            buttons.forEach(function (item) {
                const isActive = item === button;
                item.classList.toggle('is-active', isActive);
                item.setAttribute('aria-pressed', isActive ? 'true' : 'false');
            });
            applyFilter(status);
        });
    });
});
