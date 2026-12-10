const { execSync } = require("child_process");

const command =
    'copilot --agent qa-agent ' +
    '--prompt "Generate test cases for the login feature." ' +
    '--allow-tool=read --allow-tool=search ' +
    '--deny-tool=write --deny-tool=shell';

console.log("Starting QA Agent...");

const output = execSync(command, {
    encoding: "utf8",
    cwd: __dirname
});

console.log(output);

console.log("QA Agent completed.");