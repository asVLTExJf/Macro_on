# AI Decorator

Geode mod project for Geometry Dash 2.2081 / Geode 5.11.2, targeting Android 64-bit.

## Current prototype (0.1.0)

- Adds an **AI Decorator** button to the level editor.
- Adds settings for an OpenAI-compatible API URL, model name, and API key.
- The API key is stored in Geode's local mod settings.

## Not implemented yet

This commit is an interface scaffold, **not a working AI decorator**. It does not send network requests, inspect the level, generate a decoration plan, or create objects. Those parts require the next implementation stages and in-game validation.

Planned stages:
1. Read the full level's object data and summarize its layout.
2. Send a bounded prompt and object summary to the configured API.
3. Validate the returned JSON against a strict decoration schema.
4. Preview and apply decorative objects through the editor's object/undo systems.
5. Add rollback and limits so gameplay objects are never modified.

## Build

GitHub Actions builds an Android64 Geode package using Geode SDK 5.11.2. Check the Actions tab for the build status and artifact.
