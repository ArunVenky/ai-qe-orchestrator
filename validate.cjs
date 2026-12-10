
const Ajv = require("ajv");
const fs = require("fs");
const path = require("path");

const ajv = new Ajv({ allErrors: true,
    allowUnionTypes: true });

function reportFailure(kind, details) {
    if (process.env.QA_VALIDATION_DIAGNOSTICS === "1") {
        console.log("QA_VALIDATION_DIAGNOSTICS=" + JSON.stringify({ kind, ...details }));
    }
}

try {

    // LEVEL 1: JSON syntax validation

    const testCases = JSON.parse(
        fs.readFileSync(
            process.env.QA_TESTCASES_PATH || path.join(__dirname, "testcases.json"),
            "utf8"
        )
    );

    console.log("PASS: JSON syntax validation");


    // LEVEL 2: Schema validation

    const schema = JSON.parse(
        fs.readFileSync(
            path.join(__dirname, "schema.json"),
            "utf8"
        )
    );

    const validate = ajv.compile(schema);

    if (!validate(testCases)) {
        console.log("FAIL: Schema validation");
        console.log(validate.errors);
        reportFailure("schema", { errors: validate.errors });
        process.exit(1);
    }

    console.log("PASS: Schema validation");

    const quantityTestCases = testCases.filter(test => test.type !== "discount");
    const discountTestCases = testCases.filter(test => test.type === "discount");

    // LEVEL 3: Business logic validation

const incorrectTests = [];

for (const test of quantityTestCases) {

    const validQuantity =
        Number.isInteger(test.quantity) &&
        test.quantity >= 1 &&
        test.quantity <= 100;

    const expectedStatus = validQuantity ? 201 : 400;

    let reason;

    if (!Number.isInteger(test.quantity)) {
        reason = "Quantity must be an integer";
    } else if (test.quantity < 1) {
        reason = "Quantity is below minimum allowed value (1)";
    } else if (test.quantity > 100) {
        reason = "Quantity exceeds maximum allowed value (100)";
    } else {
        reason = "Valid quantity must return HTTP 201";
    }

    if (test.expectedStatus !== expectedStatus) {
        incorrectTests.push({
            testId: test.id,
            scenario: test.scenario,
            quantity: test.quantity,
            dataType: typeof test.quantity,
            aiGeneratedStatus: test.expectedStatus,
            correctExpectedStatus: expectedStatus,
            failureReason: reason
        });
    }
}

if (incorrectTests.length > 0) {

    console.log("FAIL: Business logic validation");

    for (const test of incorrectTests) {
        console.log("--------------------------------");
        console.log(`Test ID: ${test.testId}`);
        console.log(`Scenario: ${test.scenario}`);
        console.log(`Quantity: ${JSON.stringify(test.quantity)}`);
        console.log(`Data type: ${test.dataType}`);
        console.log(`AI generated status: ${test.aiGeneratedStatus}`);
        console.log(`Correct expected status: ${test.correctExpectedStatus}`);
        console.log(`Failure reason: ${test.failureReason}`);
    }

    reportFailure("cases", { testIds: incorrectTests.map(test => test.testId) });
    process.exit(1);
}

console.log("PASS: Business logic validation");

const incorrectDiscountTests = discountTestCases.filter(test => {
    const uncappedDiscount = test.orderValue * test.discountRate / 100;
    const expectedDiscount = Math.min(
        uncappedDiscount,
        test.maximumDiscount
    );

    return test.orderValue < test.minimumOrderValue ||
        uncappedDiscount <= test.maximumDiscount ||
        test.expectedDiscount !== expectedDiscount ||
        test.expectedDiscount !== test.maximumDiscount;
});

if (incorrectDiscountTests.length > 0) {
    console.log("FAIL: Discount business logic validation");
    console.log(incorrectDiscountTests);
    reportFailure("cases", { testIds: incorrectDiscountTests.map(test => test.id) });
    process.exit(1);
}

console.log("PASS: Discount business logic validation");



    // LEVEL 4: Test coverage validation

    const requiredCoverage = {

        minimumBoundary: quantityTestCases.some(t =>
            t.quantity === 1),

        maximumBoundary: quantityTestCases.some(t =>
            t.quantity === 100),

        belowMinimum: quantityTestCases.some(t =>
            t.quantity === 0),

        aboveMaximum: quantityTestCases.some(t =>
            t.quantity === 101),

        validIntermediate: quantityTestCases.some(t =>
            Number.isInteger(t.quantity) &&
            t.quantity > 1 &&
            t.quantity < 100
        ),

        decimal: quantityTestCases.some(t =>
            typeof t.quantity === "number" &&
            !Number.isInteger(t.quantity)
        ),

        string: quantityTestCases.some(t =>
            typeof t.quantity === "string"
        ),

        nullValue: quantityTestCases.some(t =>
            t.quantity === null
        ),

        boolean: quantityTestCases.some(t =>
            typeof t.quantity === "boolean"
        ),

        array: quantityTestCases.some(t =>
            Array.isArray(t.quantity)
        ),

        object: quantityTestCases.some(t =>
            t.quantity !== null &&
            typeof t.quantity === "object" &&
            !Array.isArray(t.quantity)
        )
    };

    const missingCoverage = Object.keys(requiredCoverage)
        .filter(key => !requiredCoverage[key]);

    if (missingCoverage.length > 0) {
        console.log("FAIL: Test coverage validation");
        console.log("Missing scenarios:", missingCoverage);
        reportFailure("coverage", { missingCoverage });
        process.exit(1);
    }

    console.log("PASS: Test coverage validation");


    // LEVEL 5: Duplicate test case validation

    const seenTests = new Set();
    const duplicateTests = [];

    for (const test of quantityTestCases) {

        const key = JSON.stringify([
            test.quantity,
            test.expectedStatus
        ]);

        if (seenTests.has(key)) {
            duplicateTests.push(test);
        } else {
            seenTests.add(key);
        }
    }

    if (duplicateTests.length > 0) {
        console.log("FAIL: Duplicate test case validation");
        console.log(duplicateTests);
        reportFailure("cases", { testIds: duplicateTests.map(test => test.id) });
        process.exit(1);
    }

    console.log("PASS: Duplicate test case validation");


    // EVALUATION METRICS

    const totalTests = testCases.length;

    const totalRules = Object.keys(requiredCoverage).length;

    const coveredRules = Object.values(requiredCoverage)
        .filter(Boolean).length;

    const coveragePercentage =
        (coveredRules / totalRules) * 100;

    console.log("--------------------------------");
    console.log(`Total test cases: ${totalTests}`);
    console.log(`Coverage rules: ${totalRules}`);
    console.log(`Coverage achieved: ${coveragePercentage.toFixed(0)}%`);
    console.log("Evaluation result: 5/5 levels passed");
    console.log("AI response accepted");
    console.log("--------------------------------");

} catch (error) {
    console.log("FAIL:", error.message);
    process.exitCode = 1;
}
