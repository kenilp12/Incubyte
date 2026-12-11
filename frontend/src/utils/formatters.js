export function formatCurrency(amount) {
  const numeric = Number(amount ?? 0);
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2,
  }).format(numeric);
}

export function formatDateTime(value) {
  if (!value) return '';
  const date = new Date(value);
  return new Intl.DateTimeFormat('en-IN', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date);
}

export function toDateTimeLocalInput(value) {
  if (!value) return '';
  return value.slice(0, 16);
}

export function extractApiError(error, fallback = 'Something went wrong. Please try again.') {
  const data = error?.response?.data;
  if (data?.fieldErrors) {
    const firstFieldError = Object.values(data.fieldErrors)[0];
    if (firstFieldError) return firstFieldError;
  }
  return data?.message || error?.message || fallback;
}
