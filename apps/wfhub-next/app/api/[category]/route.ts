// `GET /api/{category}.json`: the items of a Codex category.
import { notFound, respond } from "../../../server/http";
import {
  CATALOGUE_CATEGORIES,
  dataFile,
  stripJson,
} from "../../../server/routes";

export const dynamic = "force-dynamic";

export async function GET(
  _request: Request,
  { params }: { params: Promise<{ category: string }> }
) {
  const category = stripJson((await params).category);
  if (category === undefined || !CATALOGUE_CATEGORIES.includes(category))
    return respond(notFound());
  return respond(await dataFile(`/data/catalogue/${category}.json`));
}
