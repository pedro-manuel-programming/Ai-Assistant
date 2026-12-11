export class ApiError extends Error {
  constructor(message, { status, body, url } = {}) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.body = body;
    this.url = url;
  }

  static async fromResponse(response) {
    const contentType = response.headers.get("content-type") || "";
    const body = contentType.includes("application/json")
      ? await response.json().catch(() => null)
      : await response.text().catch(() => "");
    const message = typeof body === "string" && body
      ? body
      : body?.message || body?.error || `Request failed with status ${response.status}`;
    return new ApiError(message, {
      status: response.status,
      body,
      url: response.url
    });
  }
}
