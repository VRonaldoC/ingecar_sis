document.addEventListener('DOMContentLoaded', function () {
    // El botón X solo aplica al menú off-canvas; en escritorio el drawer es fijo.
    document.querySelectorAll('.drawer__close').forEach(function (close) {
        close.addEventListener('click', function (event) {
            event.preventDefault();
            const toggle = document.getElementById('nav-toggle');
            if (toggle) {
                toggle.checked = false;
            }
        });
    });

    // Tablas responsive: toma las etiquetas del encabezado y activa el modo
    // tarjetas en pantallas pequeñas (ver theme.css).
    document.querySelectorAll('.table-card .data-table').forEach(function (table) {
        const headers = Array.from(table.querySelectorAll('thead th'))
            .map(function (th) { return th.textContent.trim(); });

        table.querySelectorAll('tbody tr').forEach(function (row) {
            if (row.children.length === 1 && row.children[0].hasAttribute('colspan')) {
                row.classList.add('data-table__empty-row');
                return;
            }

            Array.from(row.children).forEach(function (cell, index) {
                if (headers[index] && !cell.hasAttribute('data-label')) {
                    cell.setAttribute('data-label', headers[index]);
                }
            });
        });

        table.classList.add('data-table--cards');
    });
});
