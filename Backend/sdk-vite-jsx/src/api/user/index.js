import { UserDto } from "./UserDto.js";

export const createUserController = client => ({
  create: async user => new UserDto(await client.post("/users", user)),
  findAll: async () => (await client.get("/users")).map(user => new UserDto(user)),
  findById: async id => new UserDto(await client.get(`/users/${id}`)),
  update: async (id, user) => new UserDto(await client.put(`/users/${id}`, user)),
  delete: id => client.delete(`/users/${id}`),
  subscribeToNotifications: (id, handlers) =>
    client.subscribe(`/users/${id}/notifications/subscribe`, { ...handlers, eventName: "notification" }),
  sendNotification: (id, message) =>
    client.post(`/users/${id}/notifications`, undefined, { message }),
  solveNotification: (id, notificationId, solution) =>
    client.post(`/users/${id}/notifications/${notificationId}/solve`, undefined, { solution })
});
