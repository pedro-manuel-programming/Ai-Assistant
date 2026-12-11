export class UserDto {
  constructor({ id = null, email = null, ...rest } = {}) {
    this.id = id;
    this.email = email;
    Object.assign(this, rest);
  }
}
