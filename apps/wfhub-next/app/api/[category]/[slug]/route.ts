// `GET /api/{category}/{slug}.json`: one item of a Codex category.
import { notFound, respond } from "../../../../server/http";
import {
  CATALOGUE_CATEGORIES,
  catalogueItem,
  isSlug,
  stripJson,
} from "../../../../server/routes";

export const dynamic = "force-dynamic";

export async function GET(
  _request: Request,
  { params }: { params: Promise<{ category: string; slug: string }> }
) {
  const { category, slug: segment } = await params;
  const slug = stripJson(segment);
  if (
    slug === undefined ||
    !CATALOGUE_CATEGORIES.includes(category) ||
    !isSlug(slug)
  )
    return respond(notFound());
  return respond(await catalogueItem(category, slug));
}
