import axiosClient from './axiosClient';

export const bookingApi = {
  bookEvent: (eventId, tickets) =>
    axiosClient.post(`/events/${eventId}/book`, { tickets }).then((res) => res.data),
  getMyBookings: () => axiosClient.get('/bookings/me').then((res) => res.data),
  cancelBooking: (id) => axiosClient.post(`/bookings/${id}/cancel`).then((res) => res.data),
  getAllBookings: (eventId) =>
    axiosClient
      .get('/bookings', {
        params: eventId ? { eventId } : {},
      })
      .then((res) => res.data),
};
