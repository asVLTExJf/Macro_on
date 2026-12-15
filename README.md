# AI Decorator

Geode mod for Geometry Dash 2.2081 Android, using Geode SDK 5.11.2.

## 0.2.0
- Adds a prompt popup to the level editor.
- Sends a bounded overview of objects sampled across the entire level to an OpenAI-compatible chat-completions API.
- Defaults to Groq and `openai/gpt-oss-120b`.
- Reuses only object IDs already marked as decoration in the level, preventing the model from inventing gameplay object IDs.
- Validates the JSON response and limits insertion to 180 objects.
- Inserts generated objects with Geometry Dash's editor string importer as an undoable action.

## Setup
1. Open Geode mod settings.
2. API URL: `https://api.groq.com/openai/v1/chat/completions`
3. Model: `openai/gpt-oss-120b`
4. Paste your Groq API key into API Key. It is stored locally; do not share it.
5. Open a level containing some existing decoration objects.
6. Press AI Decorator, describe the desired style, then Generate.

## Limitations
- Large levels are sampled (up to about 450 object records) to keep API requests bounded.
- The model can only reuse decoration IDs already present in the level.
- This is an early Android-targeted implementation. A successful CI build and in-game test are still required before it is verified.

Pushing to main runs the Android64 Geode build workflow; download the package from the Actions artifact after a successful run.
