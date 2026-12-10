@param edu.unam.talleres.dto.FormularioImportacion formulario

@template.layout.marco(
        contenido = @`
        <h1>Importar inscriptos desde CSV</h1>

        @if(formulario.mensaje() != null)
        <p class="alert alert-success">${formulario.mensaje()}</p>
        @endif
        @if(formulario.error() != null)
        <p class="alert alert-danger">${formulario.error()}</p>
        @endif

        @if(!formulario.talleres().isEmpty())
        <form method="post" action="/inscripciones/importar" enctype="multipart/form-data">
            <div class="mb-3">
                <label class="form-label" for="tallerId">Taller</label>
                <select class="form-select" id="tallerId" name="tallerId">
                    @for(var taller : formulario.talleres())
                    @if(taller.id().toString().equals(formulario.tallerId()))
                    <option value="${taller.id()}" selected>${taller.nombre()}</option>
                    @else
                    <option value="${taller.id()}">${taller.nombre()}</option>
                    @endif
                    @endfor
                </select>
            </div>
            <div class="mb-3">
                <label class="form-label" for="archivo">Archivo CSV</label>
                <input class="form-control" id="archivo" name="archivo" type="file" accept=".csv,text/csv"/>
            </div>
            <button class="btn btn-primary" type="submit">Importar</button>
        </form>
        @endif

        @if(formulario.resultado() != null)
        <h2 class="mt-4">Resultado de la importación</h2>
        <p>${formulario.resultado().inscriptos()} personas inscriptas.</p>
        @if(!formulario.resultado().rechazadas().isEmpty())
        <table class="table mt-3">
            <thead>
                <tr>
                    <th>Fila</th>
                    <th>Motivo del rechazo</th>
                </tr>
            </thead>
            <tbody>
                @for(var rechazada : formulario.resultado().rechazadas())
                <tr>
                    <td>${rechazada.numeroFila()}</td>
                    <td>${rechazada.motivo()}</td>
                </tr>
                @endfor
            </tbody>
        </table>
        @endif
        @endif
        `,
        activo = "importar"
)
