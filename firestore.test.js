const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validWatchlistPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    movieId: 550,
    title: "Fight Club",
    overview: "An insomniac office worker and a devil-may-care soap maker form an underground fight club.",
    posterUrl: "https://image.tmdb.org/t/p/w500/pB8BM7pdSp6B6Ih7QZ4DrQ3PmJK.jpg",
    backdropUrl: "https://image.tmdb.org/t/p/w1280/hZkgoQYus5vegHoetLkCJzb17zJ.jpg",
    releaseDate: "1999-10-15",
    voteAverage: 8.4,
    voteCount: 28900,
    genreNames: ["Drama", "Thriller"],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read, list, create, or delete watchlist movies", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("watchlist").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("550").set(
      validWatchlistPayload(ALICE_UID)
    )
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("550").delete()
  );
});

test("Owner can create, list, get, update, and delete watchlist movie with Kotlin-aligned payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const colRef = aliceDb.collection("users").doc(ALICE_UID).collection("watchlist");

  // Empty list query succeeds on user subcollection
  await assertSucceeds(colRef.get());

  // Create without @DocumentId `id` field
  await assertSucceeds(colRef.doc("550").set(validWatchlistPayload(ALICE_UID)));

  // Optional fields omitted (matches Kotlin .filterValues { it != null })
  const minimalPayload = validWatchlistPayload(ALICE_UID, { movieId: 603, title: "The Matrix" });
  delete minimalPayload.posterUrl;
  delete minimalPayload.backdropUrl;
  delete minimalPayload.releaseDate;
  await assertSucceeds(colRef.doc("603").set(minimalPayload));

  await assertSucceeds(colRef.doc("550").get());
  await assertSucceeds(colRef.get());

  // Partial update preserving createdAt, userId, movieId
  await assertSucceeds(
    colRef.doc("550").update({
      voteAverage: 8.5,
      voteCount: 29100,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(colRef.doc("603").delete());
});

test("Rejects ghost fields, @DocumentId id field, immutable field tampering, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const colRef = aliceDb.collection("users").doc(ALICE_UID).collection("watchlist");

  // Reject @DocumentId `id` field in body
  await assertFails(
    colRef.doc("550").set(validWatchlistPayload(ALICE_UID, { id: "550" }))
  );

  // Reject ghost field / privilege escalation
  await assertFails(
    colRef.doc("551").set(validWatchlistPayload(ALICE_UID, { isAdmin: true }))
  );

  // Reject future timestamp
  await assertFails(
    colRef.doc("552").set(
      validWatchlistPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Reject mutating createdAt or movieId on update
  await assertSucceeds(colRef.doc("550").set(validWatchlistPayload(ALICE_UID)));
  await assertFails(
    colRef.doc("550").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    colRef.doc("550").update({
      movieId: 999,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user isolation blocks Bob from reading, writing, or deleting Alice's watchlist", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("watchlist")
      .doc("550")
      .set(validWatchlistPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceWatchlist = bobDb.collection("users").doc(ALICE_UID).collection("watchlist");

  await assertFails(aliceWatchlist.get());
  await assertFails(aliceWatchlist.doc("550").get());
  await assertFails(aliceWatchlist.doc("550").update({ title: "Hijacked" }));
  await assertFails(aliceWatchlist.doc("550").delete());
  await assertFails(aliceWatchlist.doc("551").set(validWatchlistPayload(BOB_UID)));
});
