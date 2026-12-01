// `GET /api` and `/api/`: the API documentation (the Swagger page of the site).
export function GET(request: Request) {
  return Response.redirect(new URL("/swagger", request.url), 308);
}
