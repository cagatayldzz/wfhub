import { worldstateResponse } from "../../../../../server/worldstate-route";

export const dynamic = "force-dynamic";

export async function GET(
  _request: Request,
  { params }: { params: Promise<{ platform: string; section: string }> }
) {
  const { platform, section } = await params;
  return worldstateResponse(platform, section);
}
