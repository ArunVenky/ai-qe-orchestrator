const fs = require("fs");

try {
    const output = fs.readFileSync(
        "results/api-results.txt", "utf8"
    );

    // Extract JSON from AI-generated Markdown
    const match = output.match(/```json\s*([\s\S]*?)```/i);

    if (!match) {
        throw new Error("JSON artifact not found");
    }

    const data = JSON.parse(match[1]);

    console.log("PASS: JSON syntax validation");

    if (!Array.isArray(data.testCases) ||
        data.testCases.length === 0) {
        throw new Error("No test cases found");
    }

    console.log("PASS: Test cases available");

    const ids = data.testCases.map(test => test.id);

    if (ids.some(id => typeof id !== "string" || !id.trim()) ||
        new Set(ids).size !== ids.length) {
        throw new Error("Missing or duplicate test case IDs");
    }

    console.log("PASS: Unique test case IDs");

    console.log("VALIDATION SUCCESS");

} catch (error) {
    console.error("VALIDATION FAILED:", error.message);
    process.exit(1);
}