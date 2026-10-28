# Architecture diagrams from Milestone 1

These are the retained M1 architecture figures and matching editable sources. The formerly planned M2 event engine is now implemented; use [current architecture notes](../architecture_notes.md) for the executable contract. The drawings preserve the M1 design snapshot rather than claiming to be updated M2 implementation diagrams.

The M1 report embeds three black-and-white diagrams:

| Figure | Image | Editable source |
|---|---|---|
| System context | [PNG export](system_context.png) | [Editable draw.io source](system_context.drawio) |
| Component architecture | [PNG export](component_architecture.png) | [Editable draw.io source](component_architecture.drawio) |
| Shared data model | [PNG export](shared_data_model.png) | [Editable draw.io source](shared_data_model.drawio) |

Solid elements identify current modules or identifier links. Dashed elements identify planned engine or integration work; the captions explain each diagram's scope. The context diagram describes the system boundary, not a claim that every final feature is implemented.

## Authoring technology

The editable `.drawio` sources contain native shapes, text and connectors. The XML was initially generated with Python's standard-library XML tools. Each source was then loaded into draw.io (diagrams.net), and the application exported the PNG used in this directory and in the M1 report. The earlier separately rendered images have been replaced.

Export settings: PNG, 200% zoom, Diagram size, white background, and Include a copy of my diagram enabled. The embedded diagram data in each PNG was checked against its `.drawio` source for matching labels, styles, shape geometry and connector paths. The report embeds these exact PNG exports and includes a GitHub link to the editable source beside each figure.

To update a figure, open its `.drawio` file in draw.io, edit it, export a new PNG with the settings above, and replace the matching image in the report. Submit the `.drawio` files as the editable diagram sources.

The main README and M1 report include a Sourced Tools entry for draw.io. Earlier disclosure entries remain as supplied by the team for its manual review.
