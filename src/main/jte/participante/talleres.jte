@param edu.unam.talleres.dto.FormularioConsultaParticipante formulario

@template.layout.marco(
        contenido = @`
        <h1>Consultar los talleres de un participante</h1>

        @if(formulario.error() != null)
        <p class="alert alert-danger">${formulario.error()}</p>
        @endif

        <form method="get" action="/participantes">
            <input type="hidden" name="consultado" value="true"/>
            <div class="mb-3">
                <label class="form-label" for="documento">Documento</label>
                <input class="form-control" id="documento" name="documento" type="text" value="${formulario.documento()}"/>
            </div>
            <button class="btn btn-primary" type="submit">Consultar</button>
        </form>

        @if(formulario.consultado())
        <h2 class="mt-4">${formulario.nombre()}</h2>

        @if(formulario.inscripciones().isEmpty())
        <p class="alert alert-info">El participante no registra inscripciones.</p>
        @else
        <table class="table">
            <thead>
                <tr>
                    <th>Taller</th>
                    <th>Fecha de inicio</th>
                    <th>Estado de la inscripción</th>
                </tr>
            </thead>
            <tbody>
                @for(var inscripcion : formulario.inscripciones())
                <tr>
                    <td>${inscripcion.taller()}</td>
                    <td>${inscripcion.fechaInicioTexto()}</td>
                    <td>${inscripcion.estado()}</td>
                </tr>
                @endfor
            </tbody>
        </table>
        @endif
        @endif
        `,
        activo = "participante"
)
