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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated user: cannot read user profiles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
});

test("Authenticated user: can create and read their own profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
});

test("Authenticated user: cannot read another user profile", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      createdAt: new Date(Date.now() - 1000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
});

test("Authenticated user: can add favorite song to their own subcollection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("favorites")
      .doc("alkawkab")
      .set({
        userId: ALICE_UID,
        songId: "alkawkab",
        songTitle: "الكوكب",
        addedAt: new Date(Date.now() - 1000),
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("favorites")
      .doc("alkawkab")
      .get()
  );
});

test("Cross-user isolation: Alice cannot read Bob's favorites", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("favorites")
      .doc("waed_menni")
      .set({
        userId: BOB_UID,
        songId: "waed_menni",
        songTitle: "وعد مني",
        addedAt: new Date(Date.now() - 1000),
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("favorites")
      .doc("waed_menni")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("favorites")
      .get()
  );
});

test("Authenticated user: can list own favorites", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("favorites")
      .get()
  );
});

test("Authenticated owner: can create, update, list, and delete cloud channel subscription", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const subRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("subscriptions")
    .doc("id_UCrahmaRiad123");

  await assertSucceeds(
    subRef.set({
      userId: ALICE_UID,
      channelKey: "id_UCrahmaRiad123",
      channelId: "UCrahmaRiad123",
      channelTitle: "رحمة رياض - Rahma Riad",
      channelHandle: "@rahmariad",
      avatarUrl: "https://example.com/avatar.jpg",
      subscriberCountText: "2.1M",
      subscribedAt: created,
    })
  );

  await assertSucceeds(
    subRef.update({
      channelTitle: "Rahma Riad Official",
      subscriberCountText: "2.2M",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subscriptions").get()
  );

  await assertFails(
    subRef.update({
      subscribedAt: new Date(Date.now() - 100),
    })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("subscriptions")
      .doc("id_UCother")
      .set({
        id: "id_UCother",
        userId: ALICE_UID,
        channelKey: "id_UCother",
        channelTitle: "Other",
        subscribedAt: created,
      })
  );

  await assertSucceeds(subRef.delete());
});

test("Cross-user isolation & unauthenticated access: subscriptions protected", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("subscriptions")
      .doc("id_UCbobChannel")
      .set({
        userId: BOB_UID,
        channelKey: "id_UCbobChannel",
        channelId: "UCbobChannel",
        channelTitle: "Bob Channel",
        subscribedAt: created,
      });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb
      .collection("users")
      .doc(BOB_UID)
      .collection("subscriptions")
      .doc("id_UCbobChannel")
      .get()
  );

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("subscriptions")
      .doc("id_UCbobChannel")
      .get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("subscriptions").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("subscriptions")
      .doc("id_UCbobChannel")
      .delete()
  );
});

test("Cloud Downloads: owner can create, update, list, and delete download metadata; invalid writes rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const dlRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("downloads")
    .doc("yt_dQw4w9WgXcQ_FULL_VIDEO");

  // Create mirrors FirebaseRepository.upsertCloudDownload
  await assertSucceeds(
    dlRef.set({
      userId: ALICE_UID,
      downloadKey: "yt_dQw4w9WgXcQ_FULL_VIDEO",
      songId: "yt_dQw4w9WgXcQ",
      title: "رحمة رياض - الكوكب",
      downloadType: "FULL_VIDEO",
      youtubeVideoId: "dQw4w9WgXcQ",
      sourceUrl: "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
      thumbnailUrl: "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
      channelName: "Rahma Riad | رحمة رياض",
      durationFormatted: "3:45",
      fileSizeFormatted: "24.5 MB",
      downloadQuality: "HIGH",
      shortClip: false,
      downloadedAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserving downloadedAt
  await assertSucceeds(
    dlRef.update({
      title: "رحمة رياض - الكوكب (رسمي)",
      channelName: "Rahma Riad Official",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner list query
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("downloads").get()
  );

  // Reject immutable downloadedAt mutation
  await assertFails(
    dlRef.update({
      downloadedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp & ghost field & invalid enum
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("downloads")
      .doc("yt_future123_FULL_VIDEO")
      .set({
        userId: ALICE_UID,
        downloadKey: "yt_future123_FULL_VIDEO",
        songId: "yt_future123",
        title: "Future",
        downloadType: "FULL_VIDEO",
        downloadedAt: new Date(Date.now() + 60000),
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("downloads")
      .doc("yt_ghost123_FULL_VIDEO")
      .set({
        id: "yt_ghost123_FULL_VIDEO",
        userId: ALICE_UID,
        downloadKey: "yt_ghost123_FULL_VIDEO",
        songId: "yt_ghost123",
        title: "Ghost",
        downloadType: "FULL_VIDEO",
        downloadedAt: created,
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("downloads")
      .doc("yt_badtype_FULL_VIDEO")
      .set({
        userId: ALICE_UID,
        downloadKey: "yt_badtype_FULL_VIDEO",
        songId: "yt_badtype",
        title: "Bad Type",
        downloadType: "UNKNOWN_TYPE",
        downloadedAt: created,
      })
  );

  // Owner delete works naturally
  await assertSucceeds(dlRef.delete());
});

test("Cloud Downloads: cross-user and unauthenticated access strictly denied", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("downloads")
      .doc("yt_bobVid123_FULL_VIDEO")
      .set({
        userId: BOB_UID,
        downloadKey: "yt_bobVid123_FULL_VIDEO",
        songId: "yt_bobVid123",
        title: "Bob Video",
        downloadType: "FULL_VIDEO",
        downloadedAt: created,
      });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(BOB_UID).collection("downloads").get()
  );

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("downloads")
      .doc("yt_bobVid123_FULL_VIDEO")
      .get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("downloads").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("downloads")
      .doc("yt_bobVid123_FULL_VIDEO")
      .delete()
  );
});

test("Cloud Watch History: owner can create, update playedAt, list, and delete; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const histRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("watch_history")
    .doc("yt_dQw4w9WgXcQ");

  await assertSucceeds(
    histRef.set({
      userId: ALICE_UID,
      historyKey: "yt_dQw4w9WgXcQ",
      songId: "yt_dQw4w9WgXcQ",
      title: "رحمة رياض - الكوكب",
      youtubeVideoId: "dQw4w9WgXcQ",
      externalUrl: "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
      thumbnailUrl: "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
      durationFormatted: "3:45",
      viewsCount: "1.2M",
      channelName: "Rahma Riad | رحمة رياض",
      channelHandle: "@RahmaRiad",
      mediaType: "VIDEO",
      shortClip: false,
      createdAt: created,
      playedAt: created,
    })
  );

  await assertSucceeds(
    histRef.update({
      title: "رحمة رياض - الكوكب",
      playedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watch_history").get()
  );

  // Reject immutable createdAt mutation
  await assertFails(
    histRef.update({
      createdAt: new Date(Date.now() - 500),
      playedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot read or delete Alice's history
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("watch_history").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("watch_history")
      .doc("yt_dQw4w9WgXcQ")
      .delete()
  );

  await assertSucceeds(histRef.delete());
});
