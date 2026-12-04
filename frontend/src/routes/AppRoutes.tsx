import { Navigate, Route, Routes } from "react-router-dom";
import AppLayout from "../components/AppLayout";
import LayoutPublico from "../components/LayoutPublico";
import Dashboard from "../features/dashboard/Dashboard";
import BuscarClientes from "../features/clientes/BuscarClientes";
import RegistrarCliente from "../features/clientes/RegistrarCliente";
import VerCotizaciones from "../features/cotizaciones/VerCotizaciones";
import DetalleCotizacion from "../features/cotizaciones/DetalleCotizacion";
import NuevaCotizacion from "../features/cotizaciones/nueva/NuevaCotizacion";
import PrecioCotizacion from "../features/cotizaciones/precio/PrecioCotizacion";
import CorregirCotizacion from "../features/cotizaciones/corregir/CorregirCotizacion";
import PdfCotizacion from "../features/cotizaciones/PdfCotizacion";
import DetalleContrato from "../features/contratos/DetalleContrato";
import Contratos from "../features/contratos/Contratos";
import PdfContrato from "../features/contratos/PdfContrato";
import FilterTest from "../features/testComponentes/FilterTest";
import StyleTest from "../features/testComponentes/StyleTest";
import Mantenimientos from "../features/mantenimientos/Mantenimientos";
import Revisiones from "../features/revisiones/Revisiones";
import ApartadosProximos from "../features/avisos/ApartadosProximos";
import CartaRenta from "../features/cartas/CartaRenta";
import VistaPreviaCarta from "../features/cartas/VistaPreviaCarta";
import Rentas from "../features/rentas/rentas";
import DetalleCliente from "../features/clientes/DetalleCliente";
import Disponibilidad from "../features/equipos/disponibilidad/ConsultarDisponibilidad";
import Tarifas from "../features/tarifas/Tarifas";

import ConsultarEquipos from "../features/equipos/estados/ConsultarEquipos";
import FichaEquipo from "../features/equipos/historial/FichaEquipo";
import HistorialEquipo from "../features/equipos/historial/HistorialEquipo";
import RegistrarEquipo from "../features/equipos/registrar/RegistrarEquipo";
import DetalleRenta from "../features/rentas/detalle/DetalleRenta";
import EquiposRenta from "../features/rentas/detalle/EquiposRenta";
import HistorialRentas from "../features/historial-rentas/HistorialRentas";
import GenerarReporte from "../features/reportes/GenerarReporte";
import DashboardTraslados from "../features/traslados/DashboardTraslados";

import ProgramarRecoleccion from "../features/rentas-captura/ProgramarRecoleccion";
import IniciarSesion from "../features/sesion/IniciarSesion";
import RutaProtegida from "../features/sesion/RutaProtegida";
import RutaGerencia from "../features/sesion/RutaGerencia";
import Categorias from "../features/categorias/Categorias";
import Modelos from "../features/modelos/Modelos";
import FormularioModelo from "../features/modelos/FormularioModelo";
import ConsultarPersonal from "../features/personal/ConsultarPersonal";
import RegistrarPersonal from "../features/personal/RegistrarPersonal";
import EditarPersonal from "../features/personal/EditarPersonal";
import DetalleAutorizacion from "../features/cotizaciones/autorizaciones/DetalleAutorizacion";
import AutorizacionesLista from "../features/cotizaciones/autorizaciones/VerAutorizaciones";

import SolicitarCotizacion from "../features/cotizaciones/solicitudes/SolicitarCotizacion";
import SolicitudRegistrada from "../features/cotizaciones/solicitudes/SolicitudRegistrada";
import ConsultarDisponibilidadCliente from "../features/cotizaciones/solicitudes/ConsultarDisponibilidadCliente";
import VerSolicitudes from "../features/cotizaciones/solicitudes/VerSolicitudes";
import DetalleSolicitud from "../features/cotizaciones/solicitudes/DetalleSolicitud";

export default function AppRoutes() {
  return (
    <Routes>
      {/* Sin sesión solo se puede abrir esta pantalla (HU-28) */}
      <Route path="/iniciar-sesion" element={<IniciarSesion />} />

      {/* Todo lo que esté dentro de esta ruta pide sesión y muestra el menú y el encabezado */}
      <Route
        element={
          <RutaProtegida>
            <AppLayout />
          </RutaProtegida>
        }
      >
        {/* La dirección raíz redirige a Dashboard */}
        <Route path="/" element={<Navigate to="/dashboard" replace />} />
        <Route path="/dashboard" element={<Dashboard />} />

        {/*Clientes */}
        <Route path="/clientes" element={<BuscarClientes />} />
        <Route path="/clientes/registrar" element={<RegistrarCliente />} />
        <Route path="/clientes/:id" element={<DetalleCliente />} />

        {/* Cotizaciones */}
        <Route path="/cotizaciones" element={<VerCotizaciones />} />
        <Route path="/cotizaciones/nueva" element={<NuevaCotizacion />} />
        <Route path="/cotizaciones/:id" element={<DetalleCotizacion />} />
        <Route path="/cotizaciones/:id/pdf" element={<PdfCotizacion />} />
        <Route path="/cotizaciones/:id/precio" element={<PrecioCotizacion />} />
        <Route path="/cotizaciones/:id/corregir" element={<CorregirCotizacion />} />

        {/* Contratos y rentas (HU-34); el contrato se genera al aceptar la cotización (HU-23) */}
        <Route path="/contratos" element={<Contratos />} />
        
        {/* Solicitudes de cotización que llegan de la página pública */}
        <Route path="/solicitudes" element={<VerSolicitudes />} />
        <Route path="/solicitudes/:id" element={<DetalleSolicitud />} />

        {/* Contrato que se genera al aceptar la cotización (HU-23) */}
        <Route path="/contratos/:id" element={<DetalleContrato />} />
        <Route path="/contratos/:id/pdf" element={<PdfContrato />} />

        {/* Captura manual temporal: sin opción en el menú lateral*/}

        <Route path="/rentas/recoleccion" element={<ProgramarRecoleccion />} />

        {/* Revisiones */}
        <Route path="/revisiones" element={<Revisiones />} />
        {/* Traslados */}
        <Route path="/traslados" element={<DashboardTraslados />} />
        {/* Mantenimientos */}
        <Route path="/mantenimientos" element={<Mantenimientos />} />

        {/* Avisos */}
        <Route path="/apartados-proximos" element={<ApartadosProximos />} />

        {/* Detalle de renta */}
        <Route path="/rentas" element={<Rentas />} />
        <Route path="/rentas/:id" element={<DetalleRenta />} />
        {/* Equipos de la renta (Figma), desde «Equipos» en el detalle */}
        <Route path="/rentas/:id/equipos" element={<EquiposRenta />} />

        {/* Historial de rentas (OHU-22) */}
        <Route path="/historial-rentas" element={<HistorialRentas />} />
        {/* Reportes de rentas y de equipos (OHU-23), desde el Historial de rentas */}
        <Route path="/historial-rentas/reportes/:tipo" element={<GenerarReporte />} />

        {/* Carta responsiva. Provisional hasta que exista el detalle de la renta (OHU-03) */}
        <Route path="/rentas/:id/carta" element={<CartaRenta />} />
        <Route
          path="/rentas/:id/carta/vista-previa"
          element={<VistaPreviaCarta />}
        />

        {/* Equipos */}
        <Route path="/equipos" element={<ConsultarEquipos />} />
        {/* Ficha e historial de un equipo (OHU-21) */}
        <Route path="/equipos/:id" element={<FichaEquipo />} />
        <Route path="/equipos/:id/historial" element={<HistorialEquipo />} />

        {/* Disponibilidad */}
        <Route path="/disponibilidad" element={<Disponibilidad />} />

        <Route path="/categorias" element={<Categorias />} />

        {/* Modelos (HU-36) */}
        <Route path="/modelos" element={<Modelos />} />
        <Route path="/modelos/nuevo" element={<FormularioModelo />} />
        <Route path="/modelos/:id/editar" element={<FormularioModelo />} />

        {/* Personal: operadores de traslado y mecánicos (OHU-26, 27 y 28) */}
        <Route path="/personal" element={<ConsultarPersonal />} />
        <Route path="/personal/registrar" element={<RegistrarPersonal />} />
        <Route path="/personal/:id" element={<EditarPersonal />} />

        {/* Solo gerencia: el auxiliar ve «No tienes permiso» */}
        <Route element={<RutaGerencia />}>
          {/* Registrar equipo (HU-02) */}
          <Route path="/equipos/registrar" element={<RegistrarEquipo />} />

          {/* Autorizar descuento */}
          <Route path="/autorizaciones" element={<AutorizacionesLista />} />
          <Route path="/autorizaciones/:id" element={<DetalleAutorizacion />} />

          <Route path="/ingresos" />
        </Route>

        {/* para probar los elementos reutilizables*/}
        <Route path="/componentes" element={<StyleTest />} />
        <Route path="/componentes/filtros" element={<FilterTest />} />

        {/* Tarifas */}
        <Route path="/tarifas" element={<Tarifas />} />

        {/* Aquí se agregarán las demás pantallas */}
      </Route>

      {/* Páginas públicas: el cliente no inicia sesión */}
        <Route element={<LayoutPublico />}>
          {/* Solicitud de cotización */}
          <Route path="/solicitud" element={<SolicitarCotizacion />} />
          <Route path="/solicitud/registrada" element={<SolicitudRegistrada />}/>
          <Route path="/consulta" element={<ConsultarDisponibilidadCliente />} />
        </Route>
    </Routes>
  );
}