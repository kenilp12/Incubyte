import axiosClient from './axiosClient';

export const bookingApi = {
  createBooking: (payload) => axiosClient.post('/bookings', payload).then((res) => res.data),
  getMyBookings: () => axiosClient.get('/bookings/my').then((res) => res.data),
  cancelBooking: (id) => axiosClient.patch(`/bookings/${id}/cancel`).then((res) => res.data),
  getAllBookings: (eventId) =>
    axiosClient
      .get('/bookings', {
        params: eventId ? { eventId } : {},
      })
      .then((res) => res.data),
};
