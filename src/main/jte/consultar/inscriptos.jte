@param edu.unam.talleres.dto.ConsultaFormulario formulario

@template.layout.marco(
        contenido = @`
        <h1>Consultar inscriptos</h1>

        <form method="get" action="/talleres">
            <input type="hidden" name="consultado" value="true"/>
            <div class="mb-3">
                <label class="form-label" for="tallerId">Taller</label>
                <select class="form-select" id="tallerId" name="tallerId">
                    @if(formulario.tallerId().isEmpty())
                    <option value="" selected>Todos los talleres</option>
                    @else
                    <option value="">Todos los talleres</option>
                    @endif
                    @for(var taller : formulario.talleres())
                    @if(taller.id().toString().equals(formulario.tallerId()))
                    <option value="${taller.id()}" selected>${taller.nombre()}</option>
                    @else
                    <option value="${taller.id()}">${taller.nombre()}</option>
                    @endif
                    @endfor
                </select>
            </div>
            <div class="row mb-3">
                <div class="col">
                    <label class="form-label" for="desde">Desde</label>
                    <input class="form-control" type="date" id="desde" name="desde" value="${formulario.desde()}"/>
                </div>
                <div class="col">
                    <label class="form-label" for="hasta">Hasta</label>
                    <input class="form-control" type="date" id="hasta" name="hasta" value="${formulario.hasta()}"/>
                </div>
            </div>
            <button class="btn btn-primary" type="submit">Consultar</button>
        </form>

        @if(formulario.mensaje() != null)
        <p class="alert alert-danger mt-4">${formulario.mensaje()}</p>
        @endif

        @if(formulario.consultado())
        @if(formulario.inscriptos().isEmpty())
        <p class="alert alert-info mt-4">No hay inscriptos vigentes para los filtros aplicados.</p>
        @else
        <table class="table mt-4">
            <thead>
                <tr>
                    <th>Taller</th>
                    <th>Nombre</th>
                    <th>Documento</th>
                </tr>
            </thead>
            <tbody>
                @for(var inscripto : formulario.inscriptos())
                <tr>
                    <td>${inscripto.taller()}</td>
                    <td>${inscripto.nombre()}</td>
                    <td>${inscripto.documento()}</td>
                </tr>
                @endfor
            </tbody>
        </table>

        @if(formulario.totalPaginas() > 1)
        <nav aria-label="Paginación">
            <ul class="pagination">
                @if(formulario.pagina() > 0)
                <li class="page-item">
                    <a class="page-link" href="/talleres?consultado=true&tallerId=${formulario.tallerId()}&desde=${formulario.desde()}&hasta=${formulario.hasta()}&pagina=${formulario.pagina() - 1}">Anterior</a>
                </li>
                @endif
                <li class="page-item disabled">
                    <span class="page-link">Página ${formulario.pagina() + 1} de ${formulario.totalPaginas()}</span>
                </li>
                @if(formulario.pagina() + 1 < formulario.totalPaginas())
                <li class="page-item">
                    <a class="page-link" href="/talleres?consultado=true&tallerId=${formulario.tallerId()}&desde=${formulario.desde()}&hasta=${formulario.hasta()}&pagina=${formulario.pagina() + 1}">Siguiente</a>
                </li>
                @endif
            </ul>
        </nav>
        @endif

        <a class="btn btn-secondary mt-3" href="/talleres/csv?tallerId=${formulario.tallerId()}&desde=${formulario.desde()}&hasta=${formulario.hasta()}">Descargar CSV</a>
        @endif
        @endif
        `,
        activo = "consultar"
)
