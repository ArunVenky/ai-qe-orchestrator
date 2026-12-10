
# API Test Case Generation

## Role

Act as an API automation engineer.

## API Contract

{{api_contract}}

## Business Rules

{{business_rules}}

## Instructions

Generate the following test scenarios where applicable:

- Positive scenarios
- Negative scenarios
- Boundary scenarios
- Authentication scenarios
- Authorization scenarios

## Expected Output

Return valid JSON containing:

- Input
- Expected status code
- Expected behavior

## Constraints

- Adhere to the provided API contract and business rules.
- Flag undefined response codes.
- Do not invent business rules or response codes.
- Highlight missing or ambiguous API requirements.
- Return valid JSON without additional explanatory text.