// Se lanza cuando el backend responde 401: la sesión venció o se cerró (HU-28).
// SesionProvider lo escucha y manda a «Iniciar sesión».
export const EVENTO_SIN_SESION = "montacargas:sin-sesion";

function revisarSesion(respuesta: Response) {
  if (respuesta.status === 401) window.dispatchEvent(new Event(EVENTO_SIN_SESION));
}

// Función base para llamar a la API. <T> es el tipo de dato que se espera recibir.
export async function getApi<T>(
  ruta: string,
  opciones: RequestInit = {},
): Promise<T> {
  const respuesta = await fetch(`/api${ruta}`, {
    headers: { "Content-Type": "application/json" },
    ...opciones,
  });

  if (!respuesta.ok) {
    revisarSesion(respuesta);
      throw new ErrorHttp(respuesta.status);
  }

  return respuesta.json() as Promise<T>;
}

// Lee la respuesta de un envío: si trae error lo convierte en ErrorApi con el mensaje del backend
async function leerRespuesta<T>(respuesta: Response): Promise<T> {
  if (!respuesta.ok) {
    revisarSesion(respuesta);
    let datos: { mensaje?: string; errores?: Record<string, string> } = {};
    try {
      datos = await respuesta.json();
    } catch {
      // la respuesta no trae JSON
    }
    throw new ErrorApi(
      datos.mensaje ?? `No fue posible guardar (error ${respuesta.status}).`,
      datos.errores,
    );
  }

  // 204: el backend respondió bien pero sin contenido
  if (respuesta.status === 204) return undefined as T;

  return respuesta.json() as Promise<T>;
}

// Envía datos al backend y convierte sus errores en ErrorApi
async function enviarApi<T>(
  metodo: "POST" | "PUT" | "PATCH" | "DELETE",
  ruta: string,
  cuerpo: unknown,
): Promise<T> {
  const respuesta = await fetch(`/api${ruta}`, {
    method: metodo,
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(cuerpo),
  });
  return leerRespuesta<T>(respuesta);
}

// Crea un registro
export function postApi<T>(ruta: string, cuerpo: unknown): Promise<T> {
  return enviarApi<T>("POST", ruta, cuerpo);
}

// Envía archivos (multipart/form-data), por ejemplo el PDF y el XML de una factura (HU-25).
// No lleva Content-Type: el navegador lo pone solo, con el separador de las partes
export async function postFormApi<T>(ruta: string, formulario: FormData): Promise<T> {
  const respuesta = await fetch(`/api${ruta}`, {
    method: "POST",
    body: formulario,
  });
  return leerRespuesta<T>(respuesta);
}

export function putApi<T>(ruta: string, cuerpo: unknown): Promise<T> {
  return enviarApi<T>("PUT", ruta, cuerpo);
}

// Modifica parte de un registro, por ejemplo asignar o cambiar un estado
export function patchApi<T>(ruta: string, cuerpo: unknown): Promise<T> {
  return enviarApi<T>("PATCH", ruta, cuerpo);
}

// Da de baja o elimina un registro
export function deleteApi<T>(ruta: string): Promise<T> {
  return enviarApi<T>("DELETE", ruta, undefined);
}

// Error que trae el mensaje y los errores por campo que envía el backend
export class ErrorApi extends Error {
  errores: Record<string, string>;

  constructor(mensaje: string, errores: Record<string, string> = {}) {
    super(mensaje);
    this.errores = errores;
  }
}

// Error de getApi con el código HTTP (404, 500...), para no depender del texto del mensaje.
// El mensaje sigue siendo "Error 404", igual que antes, para no cambiar a quien ya lo usa
export class ErrorHttp extends Error {
  status: number;

  constructor(status: number) {
    super(`Error ${status}`);
    this.status = status;
  }
}