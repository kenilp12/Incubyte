import axiosClient from './axiosClient';

export const eventApi = {
  getEvents: ({ search = '', page = 0, size = 9 } = {}) =>
    axiosClient
      .get('/events', {
        params: {
          ...(search.trim() ? { search: search.trim() } : {}),
          page,
          size,
        },
      })
      .then((res) => res.data),
  getEventById: (id) => axiosClient.get(`/events/${id}`).then((res) => res.data),
  createEvent: (payload) => axiosClient.post('/events', payload).then((res) => res.data),
  updateEvent: (id, payload) => axiosClient.put(`/events/${id}`, payload).then((res) => res.data),
  deleteEvent: (id) => axiosClient.delete(`/events/${id}`),
};
