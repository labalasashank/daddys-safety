import { describe, it, before, after } from "node:test";
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import {
  initializeTestEnvironment,
  assertFails,
} from "@firebase/rules-unit-testing";
import { doc, getDoc, setDoc } from "firebase/firestore";

const PROJECT_ID = "demo-daddys-safety";
let testEnv;

before(async () => {
  const rulesPath = fileURLToPath(new URL("../../firestore.rules", import.meta.url));
  const rules = readFileSync(rulesPath, "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules },
  });
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), "families/fam1"), { name: "Fam 1" });
    await setDoc(doc(ctx.firestore(), "users/p1"), { familyId: "fam1", role: "PRIMARY_PARENT" });
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

describe("Firestore Default-Deny Lock (Hybrid Architecture)", () => {
  it("denies all reads and writes for both unauthenticated and authenticated clients", async () => {
    const anonDb = testEnv.unauthenticatedContext().firestore();
    await assertFails(getDoc(doc(anonDb, "families/fam1")));
    await assertFails(setDoc(doc(anonDb, "families/fam2"), { name: "Nope" }));

    const p1Db = testEnv.authenticatedContext("p1").firestore();
    await assertFails(getDoc(doc(p1Db, "families/fam1")));
    await assertFails(getDoc(doc(p1Db, "users/p1")));
    await assertFails(setDoc(doc(p1Db, "devices/dev1"), { familyId: "fam1" }));
  });
});
