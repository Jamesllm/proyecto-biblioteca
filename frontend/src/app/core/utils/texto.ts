/** Pasa un texto a minúsculas y sin tildes para compararlo en búsquedas. */
export function normalizar(texto: string | null | undefined): string {
  return (texto ?? '')
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .toLowerCase()
    .trim();
}

const ETIQUETAS_ESPECIALES: Record<string, string> = {
  YAPE_PLIN: 'Yape o Plin',
};

/** Convierte un valor de la API como EN_MANTENIMIENTO en texto legible: "En mantenimiento". */
export function etiquetaEnum(valor: string | null | undefined): string {
  if (!valor) {
    return '';
  }
  if (ETIQUETAS_ESPECIALES[valor]) {
    return ETIQUETAS_ESPECIALES[valor];
  }
  const texto = valor.replaceAll('_', ' ').toLowerCase();
  return texto.charAt(0).toUpperCase() + texto.slice(1);
}
