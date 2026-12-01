import { notFound, respond } from "../../../../server/http";
import {
  dataFile,
  MASTERY_CATEGORIES,
  stripJson,
} from "../../../../server/routes";

export const dynamic = "force-dynamic";

export async function GET(
  _request: Request,
  { params }: { params: Promise<{ name: string }> }
) {
  const name = stripJson((await params).name);
  if (name === undefined || !MASTERY_CATEGORIES.includes(name))
    return respond(notFound());
  return respond(await dataFile(`/data/mastery/${name}.json`));
}
