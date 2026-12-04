const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validPaydayPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    label: "Primary Paycheck",
    amountCents: 245000,
    scheduleType: "NTH_WEEKDAY",
    dayOfMonth: 30,
    nthOrdinal: 3,
    dayOfWeek: 3,
    anchorDate: "2026-12-16",
    active: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validCalendarItemPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    dateKey: "2026-12-16",
    itemType: "BILL",
    title: "Electric Utility",
    amountCents: 13500,
    completed: false,
    notes: "Auto-draft after paycheck clears",
    reminderEnabled: true,
    reminderTime: "09:00",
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

test("Unauthenticated access is denied across paydayRules and calendarItems", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/paydayRules`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/calendarItems`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/paydayRules`).doc("rule_1").set(validPaydayPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/calendarItems`).doc("item_1").set(validCalendarItemPayload(ALICE_UID))
  );
});

test("Owner can list empty subcollections, create, update, and delete PaydayRule", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const rulesCol = aliceDb.collection(`users/${ALICE_UID}/paydayRules`);

  // Empty list query succeeds
  await assertSucceeds(rulesCol.get());

  // Create valid 3rd Wednesday rule
  await assertSucceeds(rulesCol.doc("rule_wed").set(validPaydayPayload(ALICE_UID)));

  // Partial update succeeds while preserving createdAt & userId
  await assertSucceeds(
    rulesCol.doc("rule_wed").update({
      label: "Updated Paycheck",
      amountCents: 260000,
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject Ghost Field / Shadow Update
  await assertFails(
    rulesCol.doc("rule_ghost").set(validPaydayPayload(ALICE_UID, { isAdmin: true }))
  );

  // Reject @DocumentId `id` field inside payload
  await assertFails(
    rulesCol.doc("rule_with_id").set(validPaydayPayload(ALICE_UID, { id: "rule_with_id" }))
  );

  // Reject immutable createdAt mutation on update
  await assertFails(
    rulesCol.doc("rule_wed").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    rulesCol.doc("rule_future").set(validPaydayPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Delete succeeds for owner
  await assertSucceeds(rulesCol.doc("rule_wed").delete());
});

test("Owner can create, toggle, edit, and delete CalendarItem across all 5 categories", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const itemsCol = aliceDb.collection(`users/${ALICE_UID}/calendarItems`);

  await assertSucceeds(itemsCol.get());

  // Create BILL, TODO, SHOPPING, REMINDER, NOTE
  await assertSucceeds(itemsCol.doc("bill_1").set(validCalendarItemPayload(ALICE_UID)));
  await assertSucceeds(
    itemsCol.doc("todo_1").set(
      validCalendarItemPayload(ALICE_UID, {
        itemType: "TODO",
        title: "Call insurance",
        amountCents: 0,
        notes: "",
        reminderEnabled: false,
        reminderTime: "",
      })
    )
  );
  await assertSucceeds(
    itemsCol.doc("shop_1").set(
      validCalendarItemPayload(ALICE_UID, {
        itemType: "SHOPPING",
        title: "Milk, eggs, coffee",
        amountCents: 0,
        notes: "",
        reminderEnabled: false,
        reminderTime: "",
      })
    )
  );
  await assertSucceeds(
    itemsCol.doc("rem_1").set(
      validCalendarItemPayload(ALICE_UID, {
        itemType: "REMINDER",
        title: "Submit timesheet",
        amountCents: 0,
        reminderEnabled: true,
        reminderTime: "16:30",
      })
    )
  );
  await assertSucceeds(
    itemsCol.doc("note_1").set(
      validCalendarItemPayload(ALICE_UID, {
        itemType: "NOTE",
        title: "Car registration due next week",
        amountCents: 0,
        notes: "Check emissions certificate",
        reminderEnabled: false,
        reminderTime: "",
      })
    )
  );
  await assertSucceeds(
    itemsCol.doc("income_1").set(
      validCalendarItemPayload(ALICE_UID, {
        itemType: "INCOME",
        title: "Bonus added to payday",
        amountCents: 15000,
        completed: false,
        notes: "",
        reminderEnabled: false,
        reminderTime: "",
      })
    )
  );
  await assertSucceeds(
    itemsCol.doc("expense_1").set(
      validCalendarItemPayload(ALICE_UID, {
        itemType: "EXPENSE",
        title: "Groceries & Gas",
        amountCents: 6500,
        completed: true,
        notes: "",
        reminderEnabled: false,
        reminderTime: "",
      })
    )
  );

  // Partial update: toggle completed
  await assertSucceeds(
    itemsCol.doc("bill_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid dateKey format
  await assertFails(
    itemsCol.doc("bad_date").set(validCalendarItemPayload(ALICE_UID, { dateKey: "12/16/2026" }))
  );

  // Reject invalid reminderTime format
  await assertFails(
    itemsCol.doc("bad_time").set(validCalendarItemPayload(ALICE_UID, { reminderTime: "25:99" }))
  );

  // Reject invalid itemType enum
  await assertFails(
    itemsCol.doc("bad_type").set(validCalendarItemPayload(ALICE_UID, { itemType: "UNKNOWN" }))
  );

  // Reject negative amount
  await assertFails(
    itemsCol.doc("neg_amt").set(validCalendarItemPayload(ALICE_UID, { amountCents: -100 }))
  );

  // Delete succeeds
  await assertSucceeds(itemsCol.doc("bill_1").delete());
});

test("Cross-user isolation prevents Bob from reading or modifying Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection(`users/${ALICE_UID}/paydayRules`).doc("alice_rule").set(validPaydayPayload(ALICE_UID));
    await db.collection(`users/${ALICE_UID}/calendarItems`).doc("alice_item").set(validCalendarItemPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/paydayRules`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/paydayRules`).doc("alice_rule").get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/paydayRules`).doc("alice_rule").update({ label: "Hijacked" }));
  await assertFails(bobDb.collection(`users/${ALICE_UID}/paydayRules`).doc("alice_rule").delete());

  await assertFails(bobDb.collection(`users/${ALICE_UID}/calendarItems`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/calendarItems`).doc("alice_item").get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/calendarItems`).doc("alice_item").update({ completed: true }));
  await assertFails(bobDb.collection(`users/${ALICE_UID}/calendarItems`).doc("alice_item").delete());

  // Also reject spoofing userId inside own collection
  await assertFails(
    bobDb.collection(`users/${BOB_UID}/calendarItems`).doc("spoof").set(validCalendarItemPayload(ALICE_UID))
  );
});

test("Owner can manage PaydayBillTemplate linked to PaydayRule; orphan paydayRuleId fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Orphan payday bill without existing paydayRule must be rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/paydayBills`).doc("pb_orphan").set({
      userId: ALICE_UID,
      paydayRuleId: "missing_rule",
      title: "Rent",
      amountCents: 95000,
      notes: "Paid on 3rd Wed",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create parent PaydayRule first
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/paydayRules`).doc("rule_ssdi").set(validPaydayPayload(ALICE_UID))
  );

  // Create linked PaydayBillTemplate
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/paydayBills`).doc("pb_rent").set({
      userId: ALICE_UID,
      paydayRuleId: "rule_ssdi",
      title: "Rent",
      amountCents: 95000,
      notes: "Must pay on payday",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Deterministic check-off CalendarItem ID for that payday occurrence succeeds
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/calendarItems`).doc("pb_pb_rent_2026-12-16").set(
      validCalendarItemPayload(ALICE_UID, {
        title: "Rent",
        amountCents: 95000,
        completed: true,
      })
    )
  );

  // Cross-user read denied
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/paydayBills`).get());
});

