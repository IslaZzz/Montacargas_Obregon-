import { Outlet } from 'react-router-dom'
import { TELEFONO_LLAMADA, TELEFONO_OFICINA } from '../features/cotizaciones/solicitudes/solicitudesUtils'
import '../styles/layout-publico.css'

// Encabezado de las páginas públicas: no pide sesión ni muestra el menú
export default function LayoutPublico() {
  return (
    <div className="publico">
      <header className="publico-encabezado">
        <div className="publico-marca">
          <span aria-hidden="true">🚜</span>
          <strong>Montacargas Obregón.</strong>
        </div>

        {/* Laptop: teléfono con etiqueta */}
        <a className="publico-telefono solo-laptop" href={`tel:${TELEFONO_LLAMADA}`}>
          <span className="material-symbols-rounded">call</span>
          <span>
            <small>¿Dudas? Llámanos</small>
            <strong>{TELEFONO_OFICINA}</strong>
          </span>
        </a>

        {/* Celular: botón para llamar */}
        <a className="publico-llamar solo-celular" href={`tel:${TELEFONO_LLAMADA}`}>
          <span className="material-symbols-rounded">call</span>
          Llamar
        </a>
      </header>

      <main className="publico-contenido">
        <Outlet />
      </main>
    </div>
  )
}