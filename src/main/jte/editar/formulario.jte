@param edu.unam.talleres.dto.FormularioEdicionTaller formulario

@template.layout.marco(
        contenido = @`
        <h1>Editar un taller</h1>

        @if(formulario.mensaje() != null)
        <p class="alert alert-success">${formulario.mensaje()}</p>
        @endif
        @if(formulario.error() != null)
        <p class="alert alert-danger">${formulario.error()}</p>
        @endif

        @if(formulario.talleres().isEmpty())
        <p class="alert alert-info">No hay talleres para editar.</p>
        @else
        <table class="table">
            <thead>
                <tr>
                    <th>Nombre</th>
                    <th>Fecha de inicio</th>
                    <th>Fecha límite de inscripción</th>
                    <th>Cupo</th>
                    <th>Inscriptos vigentes</th>
                    <th></th>
                </tr>
            </thead>
            <tbody>
                @for(var taller : formulario.talleres())
                <tr>
                    <td>${taller.nombre()}</td>
                    <td>${taller.fechaTexto()}</td>
                    <td>${taller.fechaLimiteTexto()}</td>
                    <td>${taller.cupo()}</td>
                    <td>${taller.vigentes()}</td>
                    <td><a class="btn btn-sm btn-outline-primary" href="/talleres/editar?tallerId=${taller.id()}">Editar</a></td>
                </tr>
                @endfor
            </tbody>
        </table>
        @endif

        @if(formulario.seleccionado())
        <h2 class="mt-4">Datos del taller</h2>
        <form method="post" action="/talleres/editar">
            <input type="hidden" name="tallerId" value="${formulario.tallerId()}"/>
            <input type="hidden" name="version" value="${formulario.version()}"/>
            <div class="mb-3">
                <label class="form-label" for="nombre">Nombre</label>
                <input class="form-control" id="nombre" name="nombre" type="text" value="${formulario.nombre()}"/>
            </div>
            <div class="mb-3">
                <label class="form-label" for="fecha">Fecha de inicio</label>
                <input class="form-control" id="fecha" name="fecha" type="text" placeholder="dd/mm/aaaa" value="${formulario.fecha()}"/>
            </div>
            <div class="mb-3">
                <label class="form-label" for="fechaLimiteInscripcion">Fecha límite de inscripción</label>
                <input class="form-control" id="fechaLimiteInscripcion" name="fechaLimiteInscripcion" type="text" placeholder="dd/mm/aaaa" value="${formulario.fechaLimiteInscripcion()}"/>
            </div>
            <div class="mb-3">
                <label class="form-label" for="cupo">Cupo</label>
                <input class="form-control" id="cupo" name="cupo" type="text" value="${formulario.cupo()}"/>
            </div>
            <button class="btn btn-primary" type="submit">Guardar</button>
        </form>
        @endif
        `,
        activo = "editar"
)
