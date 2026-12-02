const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_A = "admin_okvision_a";
const ADMIN_B = "admin_other_b";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

const past = () => new Date(Date.now() - 2000);
const future = () => new Date(Date.now() + 60000);

test("Unauthenticated user cannot read or write any institute collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection(`users/${ADMIN_A}/students`).get());
  await assertFails(db.collection(`users/${ADMIN_A}/feePayments`).get());
  await assertFails(
    db.doc(`users/${ADMIN_A}/students/stu_1`).set({
      studentCode: "OVI-2026-0001",
      fullName: "Aarav Sharma",
      className: "Class 10th",
      status: "Active",
      createdAt: past(),
      updatedAt: past(),
    })
  );
});

test("Cross-user isolation: Admin B cannot list, read, write, or delete Admin A records", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${ADMIN_A}/students/stu_1`).set({
      studentCode: "OVI-2026-0001",
      fullName: "Priya Verma",
      className: "Class 12th",
      status: "Active",
      phone: "9876543210",
      createdAt: past(),
      updatedAt: past(),
    });
  });

  const dbB = testEnv.authenticatedContext(ADMIN_B).firestore();
  await assertFails(dbB.collection(`users/${ADMIN_A}/students`).get());
  await assertFails(dbB.doc(`users/${ADMIN_A}/students/stu_1`).get());
  await assertFails(
    dbB.doc(`users/${ADMIN_A}/students/stu_1`).update({ fullName: "Hijacked", updatedAt: past() })
  );
  await assertFails(dbB.doc(`users/${ADMIN_A}/students/stu_1`).delete());
});

test("Students: valid Kotlin create, partial update, list, and delete succeed; shadow/bad fields fail", async () => {
  const db = testEnv.authenticatedContext(ADMIN_A).firestore();
  const created = past();

  // Empty list query must succeed (no existing() reference on allow list)
  await assertSucceeds(db.collection(`users/${ADMIN_A}/students`).get());

  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/students/stu_1`).set({
      studentCode: "OVI-2026-0001",
      fullName: "Rohan Mehta",
      dob: "2011-05-14",
      gender: "Male",
      phone: "9811122233",
      fatherName: "Rajesh Mehta",
      motherName: "Sunita Mehta",
      guardianPhone: "9811122233",
      className: "Class 10th",
      section: "A",
      batch: "Morning",
      admissionDate: "2026-04-02",
      academicSession: "2026-27",
      subjects: ["Mathematics", "Science"],
      status: "Active",
      admissionHistory: ["2026-04-02: Admitted to Class 10th"],
      demoData: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserving createdAt
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/students/stu_1`).update({
      batch: "Evening",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / @DocumentId 'id' leakage
  await assertFails(
    db.doc(`users/${ADMIN_A}/students/stu_2`).set({
      id: "stu_2",
      studentCode: "OVI-2026-0002",
      fullName: "Bad Payload",
      className: "Class 9th",
      status: "Active",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject mutating createdAt
  await assertFails(
    db.doc(`users/${ADMIN_A}/students/stu_1`).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    db.doc(`users/${ADMIN_A}/students/stu_3`).set({
      studentCode: "OVI-2026-0003",
      fullName: "Future Kid",
      className: "Class 8th",
      status: "Active",
      createdAt: future(),
      updatedAt: future(),
    })
  );

  // Reject invalid status enum
  await assertFails(
    db.doc(`users/${ADMIN_A}/students/stu_4`).set({
      studentCode: "OVI-2026-0004",
      fullName: "Invalid Status",
      className: "Class 8th",
      status: "Suspended",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(db.doc(`users/${ADMIN_A}/students/stu_1`).delete());
});

test("Fees, Attendance, Exams, Expenses, Library, Inventory, Settings payloads match Kotlin schemas", async () => {
  const db = testEnv.authenticatedContext(ADMIN_A).firestore();
  const ts = past();

  // Settings
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/settings/institute`).set({
      instituteName: "OK Vision Institute",
      activeSession: "2026-27",
      sessions: ["2025-26", "2026-27"],
      receiptPrefix: "OVI-RCP",
      attendanceThreshold: 75,
      notifyFees: true,
      notifyAttendance: true,
      notifyExams: true,
      currencySymbol: "₹",
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Class & Subject
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/classes/cls_10`).set({
      name: "Class 10th",
      gradeNumber: 10,
      sections: ["A", "B"],
      batches: ["Morning", "Evening"],
      classroom: "Room 201",
      academicSession: "2026-27",
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/subjects/sub_math`).set({
      name: "Mathematics",
      code: "MTH-10",
      className: "Class 10th",
      maxMarks: 100,
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Teacher & Leave & Role
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/teachers/tch_1`).set({
      employeeCode: "OVI-T01",
      fullName: "Dr. Meena Nair",
      qualification: "M.Sc. Physics",
      monthlySalary: 32000,
      status: "Active",
      assignedClasses: ["Class 10th", "Class 12th"],
      assignedSubjects: ["Physics"],
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/staffLeaves/lv_1`).set({
      teacherId: "tch_1",
      teacherName: "Dr. Meena Nair",
      fromDate: "2026-12-02",
      toDate: "2026-12-03",
      reason: "Family event",
      status: "Approved",
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/staffRoles/role_1`).set({
      roleName: "Senior Faculty",
      description: "Attendance, Homework, Exams",
      permissions: ["attendance.write", "homework.write", "exams.write"],
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Attendance
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/attendance/att_1`).set({
      targetType: "Student",
      date: "2026-12-01",
      className: "Class 10th",
      batch: "Morning",
      personId: "stu_1",
      personName: "Rohan Mehta",
      status: "Present",
      editHistory: [],
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Fee Structure, Fee Plan, Fee Payment
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/feeStructures/fs_1`).set({
      className: "Class 10th",
      academicSession: "2026-27",
      frequency: "Monthly",
      tuitionFee: 2500,
      admissionFee: 1000,
      examFee: 300,
      otherFee: 0,
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/feePlans/fp_1`).set({
      studentId: "stu_1",
      studentName: "Rohan Mehta",
      studentCode: "OVI-2026-0001",
      className: "Class 10th",
      academicSession: "2026-27",
      planTitle: "Dec 2026 Tuition",
      frequency: "Monthly",
      baseAmount: 2500,
      admissionFee: 0,
      extraCharges: 0,
      discountAmount: 200,
      concessionReason: "Merit Scholarship",
      totalPayable: 2300,
      paidAmount: 0,
      dueDate: "2026-12-10",
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/feePayments/pay_1`).set({
      receiptNumber: "OVI-RCP-1001",
      feePlanId: "fp_1",
      studentId: "stu_1",
      studentName: "Rohan Mehta",
      studentCode: "OVI-2026-0001",
      className: "Class 10th",
      amount: 1500,
      paymentDate: "2026-12-01",
      paymentMethod: "UPI",
      referenceNo: "UTR998877",
      collectedBy: "Admin",
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Payment amount must be > 0
  await assertFails(
    db.doc(`users/${ADMIN_A}/feePayments/pay_zero`).set({
      receiptNumber: "OVI-RCP-1002",
      feePlanId: "fp_1",
      studentId: "stu_1",
      studentName: "Rohan Mehta",
      amount: 0,
      paymentDate: "2026-12-01",
      paymentMethod: "Cash",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Exams & Marks
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/exams/ex_1`).set({
      title: "Unit Test 2",
      examType: "Unit Test",
      className: "Class 10th",
      academicSession: "2026-27",
      startDate: "2026-12-15",
      endDate: "2026-12-18",
      subjects: ["Mathematics", "Science"],
      maxMarksPerSubject: 50,
      passPercent: 35,
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/examMarks/mk_1`).set({
      examId: "ex_1",
      examTitle: "Unit Test 2",
      studentId: "stu_1",
      studentName: "Rohan Mehta",
      studentCode: "OVI-2026-0001",
      className: "Class 10th",
      subjectMarks: { Mathematics: 46, Science: 43 },
      maxMarksPerSubject: 50,
      absentFlag: false,
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Homework, Study Material, Library, Timetable, Calendar, Announcements, Expenses, Inventory
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/homework/hw_1`).set({
      title: "Trigonometry Practice Sheet",
      className: "Class 10th",
      subjectName: "Mathematics",
      dueDate: "2026-12-05",
      status: "Open",
      completedStudentIds: [],
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/studyMaterials/mat_1`).set({
      title: "Quadratic Equations Formula Notes",
      category: "Notes",
      className: "Class 10th",
      subjectName: "Mathematics",
      fileName: "quadratic_notes.pdf",
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/libraryBooks/bk_1`).set({
      title: "Concepts of Physics Vol 1",
      author: "H.C. Verma",
      totalCopies: 5,
      availableCopies: 4,
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Available copies cannot exceed total copies
  await assertFails(
    db.doc(`users/${ADMIN_A}/libraryBooks/bk_bad`).set({
      title: "Bad Copies",
      author: "Author",
      totalCopies: 2,
      availableCopies: 5,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/libraryIssues/iss_1`).set({
      bookId: "bk_1",
      bookTitle: "Concepts of Physics Vol 1",
      borrowerType: "Student",
      borrowerId: "stu_1",
      borrowerName: "Rohan Mehta",
      issueDate: "2026-12-01",
      dueDate: "2026-12-15",
      status: "Issued",
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/timetable/tt_1`).set({
      dayOfWeek: "Monday",
      startTime: "08:00",
      endTime: "09:00",
      className: "Class 10th",
      batch: "Morning",
      subjectName: "Mathematics",
      teacherName: "Dr. Meena Nair",
      classroom: "Room 201",
      status: "Scheduled",
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/calendarEvents/ev_1`).set({
      title: "Winter Break Begins",
      eventType: "Holiday",
      date: "2026-12-25",
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/announcements/ann_1`).set({
      title: "Unit Test Schedule Released",
      category: "Examination",
      targetClass: "Class 10th",
      message: "Unit Test 2 starts Dec 15.",
      publishedDate: "2026-12-01",
      whatsappReadyText: "*OK Vision Institute*\nUnit Test 2 starts Dec 15.",
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/expenses/exp_1`).set({
      title: "Monthly Electricity Bill",
      category: "Electricity",
      amount: 4200,
      expenseDate: "2026-12-01",
      paymentMethod: "UPI",
      paidTo: "State Power Board",
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.doc(`users/${ADMIN_A}/inventory/inv_1`).set({
      name: "Student Wooden Desks",
      category: "Desks & Chairs",
      quantity: 30,
      unitCost: 2200,
      condition: "Good",
      location: "Room 201",
      maintenanceHistory: [],
      demoData: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
