# Stock components (`:defaults`)

`DefaultSduiRegistry` is the opt-in pack of ready-made components. A host app gets a working UI with
no models or renderers of its own:

```kotlin
val blueprint = Blueprint(DefaultSduiRegistry)

// Stock plus your own, or restyle one stock type:
val blueprint = Blueprint(sduiRegistry {
    include(DefaultSduiRegistry)
    component<ScheduleCard>("schedule_card") { c, mod, scope -> … }
    component<SduiText>("text", replace = true) { c, mod, _ -> … }
})
```

## Conventions

- `type` is a lowercase noun, keys are `snake_case`, sizes are **dp numbers**, font sizes **sp numbers**.
- Matching is case-sensitive: keys, `type` values and enum strings.
- Every enum-like string falls back to a documented default on an unknown value; it never throws.
  A newer server can therefore talk to an older app.
- A **required** field has no default. If it is missing, only that node degrades to a placeholder
  (debug builds) or nothing (release); its siblings still render.
- Any component accepts an optional `modifier` (box model, plus the typography fields below).
- Any component accepts an optional string `id`, unique per screen. An `id` that is not a string, or is blank, is
  ignored and reported as `FieldIgnored`.
  A host component keeps it by implementing `SduiIdentifiable`.
- `alignment` on a child's `modifier` is read by its parent: column `start|center|end`,
  row `top|center|bottom`, box `top_start|top_center|top_end|center_start|center|center_end|bottom_start|bottom_center|bottom_end`.
  `weight` is honoured by `row` and `column`.

## Colours

`background_color`, `border_color`, `text_color` and the divider's `color` take `#RGB`, `#RRGGBB`,
`#AARRGGBB`, or a theme role written `"@role"`. A role is resolved when drawn, so it follows light and dark.
An unknown role is ignored, like a malformed hex, and the field's default applies.

> **Warning:** roles need a resolver. Without one, every `"@role"` colour is silently ignored.

```kotlin
MaterialTheme(colorScheme) {
    ProvideMaterialColorRoles { // blueprint-defaults
        BlueprintRenderer(screen, blueprint, onAction = ::handle)
    }
}
```

Without `blueprint-defaults`, provide your own `SduiColorResolver` through `LocalSduiColorResolver`. Host
components that draw server colours themselves pass `LocalSduiColorResolver.current` to `toColorOrNull`,
`toComposeModifier` or `toTextStyle`.

The roles are the Material 3 `ColorScheme` roles (the `*_fixed` ones are not included):

`primary`, `on_primary`, `primary_container`, `on_primary_container`, `inverse_primary`, `secondary`, `on_secondary`, `secondary_container`, `on_secondary_container`, `tertiary`, `on_tertiary`, `tertiary_container`, `on_tertiary_container`, `background`, `on_background`, `surface`, `on_surface`, `surface_variant`, `on_surface_variant`, `surface_tint`, `inverse_surface`, `inverse_on_surface`, `error`, `on_error`, `error_container`, `on_error_container`, `outline`, `outline_variant`, `scrim`, `surface_bright`, `surface_dim`, `surface_container`, `surface_container_high`, `surface_container_highest`, `surface_container_low`, `surface_container_lowest`.

## Typography on `modifier` (all optional)

| Key | Meaning |
|---|---|
| `text_color` | a [colour](#colours) |
| `font_size` | sp |
| `font_weight` | 100–900 (clamped) |

Read by `text` and `button`. Host components can reuse them with `modifier.toTextStyle(base)`.

## Vocabulary

| `type` | Fields (**required** in bold) | Notes |
|---|---|---|
| `text` | **`text`**, `style` `display\|headline\|title\|body\|label` (default `body`), `max_lines`, `align` `start\|center\|end` | |
| `image` | `url`, `content_description`, `scale` `fit\|crop\|fill` (default `fit`), `aspect_ratio`, `shape` `rectangle\|circle`, `fallback`, `placeholder_color` | Coil; see [images](#images) |
| `button` | **`text`**, `action`, `variant` `filled\|outlined\|text` (default `filled`) | disabled when `action` is absent or [running](#actions) |
| `card` | `children`, `action` | tappable when `action` is set and not [running](#actions) |
| `column` | `children`, `arrangement` `start\|center\|end\|space_between\|space_around\|space_evenly`, `scrollable` (default false) | |
| `row` | `children`, `arrangement` (same set) | |
| `box` | `children` | |
| `list` | `children`, `orientation` `vertical\|horizontal`, `spacing` (dp), `content_padding` (`start`, `top`, `end`, `bottom`, dp) | lazy; the padding scrolls with the items |
| `spacer` | `size` (dp, default 8) | |
| `divider` | `thickness` (dp, default 1), `color` ([colour](#colours)) | |
| `dialog` | **`primary`**, `secondary`, `title`, `message`, `dismissible` (default true), `on_dismiss` | a modal [dialog](#dialogs); `modifier` is not used |
| `icon` | **`icon`**, `content_description`, `tint` (hex or a theme role such as `@primary`) | 24dp unless `modifier` sizes it; see [icons](#icons) |
| `icon_button` | **`icon`**, **`content_description`**, `action`, `tint` (hex or a theme role such as `@primary`) | disabled when `action` is absent or [running](#actions); see [icons](#icons) |
| `top_bar` | `title`, `navigation_icon`, `actions`, `alignment` `start\|center` (default `start`), `background_color`, `content_color` | see [top bar](#top-bar) |
| `gradient` | `direction` `vertical\|horizontal` (default `vertical`), `stops` | see [gradients](#gradients) |

Action: `{"type": "navigate", "destination": "…", "params": {"k": "v"}}` → `NavigateAction`.

## Images

```json
{"type": "image", "url": null, "aspect_ratio": 0.667, "content_description": "Ann Berg",
 "fallback": {"color": "@surface_variant", "text": "AB"}}
```

`fallback` is shown when `url` is null, absent or blank, or fails to load. It draws `text` as sent, or else
the [icon](#icons) named `icon`, on `color`. `placeholder_color` shows while the picture loads.
A malformed `fallback` (like a list's `content_padding`) is dropped and reported; the node stays.
`aspect_ratio` is width over height, ignored outside 0.1 to 10; give the image a width or let it take the room it has. `circle` makes
it square unless `aspect_ratio` says otherwise; for round corners use `modifier.corner_radius`.

## Gradients

A scrim over an image, fading into the screen's background:

```json
{"type": "box", "children": [
  {"type": "image", "url": "https://example.com/b.jpg", "aspect_ratio": 1.778},
  {"type": "gradient", "stops": [
    {"offset": 0.5, "color": "@background", "alpha": 0},
    {"offset": 1, "color": "@background"}]}]}
```

In a `box` it covers the box unless `modifier` sets `width` or `height` (set both then); elsewhere it needs
a size. `vertical` runs top to bottom, `horizontal` from the start side. It draws nothing with fewer than two
stops, or when any colour does not resolve; theme roles need `ProvideMaterialColorRoles`.

## Icons

`icon` and `icon_button` take a name from this set (filled Material Icons):

`search`, `arrow_back`, `close`, `menu`, `more_vert`, `favorite`, `favorite_border`, `share`, `star`, `star_border`, `star_half`, `person`, `home`, `settings`, `play_arrow`, `info`, `check`, `add`, `delete`, `edit`, `bookmark`, `bookmark_border`, `chevron_right`, `expand_more`, `refresh`, `error`, `image`, `movie`.

`back` is an alias of `arrow_back`. `arrow_back`, `chevron_right` and `star_half` are mirrored in
right-to-left layouts. An unknown name draws nothing, and an `icon_button` with one is left out entirely.

```json
{"type": "icon_button", "icon": "share", "content_description": "Share",
 "action": {"type": "navigate", "destination": "share"}}
```

An app adds its own names, or replaces stock ones, with `LocalSduiIcons`:

```kotlin
CompositionLocalProvider(LocalSduiIcons provides mapOf("logo" to Logo)) {
    BlueprintRenderer(screen, blueprint)
}
```

## Top bar

Send it as the screen's `top_bar`, next to `body`, so that it stays put while the body scrolls. The object **must**
carry `"type": "top_bar"`: without it the bar decodes as `UnknownComponent`, and release builds show nothing:

```json
{
  "top_bar": {
    "type": "top_bar",
    "title": {"type": "text", "text": "Details", "style": "title"},
    "navigation_icon": {"type": "icon_button", "icon": "back", "content_description": "Back",
      "action": {"type": "navigate", "destination": "back"}},
    "actions": [{"type": "icon_button", "icon": "share", "content_description": "Share",
      "action": {"type": "navigate", "destination": "share"}}],
    "background_color": "@surface"
  },
  "body": {"type": "column", "children": []}
}
```

`title`, `navigation_icon` and each of `actions` are ordinary components. The two colours take hex or a
theme role; set the bar's colour with `background_color` here, not on `modifier`, which the bar covers.

- `BlueprintRenderer(screen, …)` draws the bar above the body. It uses no Scaffold.
- The bar pads for the status bar. Inside your own `Scaffold`, mark its padding as handled with
  `Modifier.padding(padding).consumeWindowInsets(padding)`, or the inset is applied twice.
- To hide the navigation icon, for example under gesture navigation, provide
  `LocalSduiShowNavigationIcon provides false`.

## Dialogs

`dialog` is a Material 3 alert with one or two buttons. A server sends it, or the app builds it itself.

```json
{ "type": "dialog", "title": "No connection", "message": "Check your network and try again.",
  "primary": { "label": "Retry", "action": { "type": "navigate", "destination": "reload" }, "disabled_seconds": 5 },
  "secondary": { "label": "Close" },
  "dismissible": true, "on_dismiss": { "type": "navigate", "destination": "back" } }
```

A button has a **`label`**, an optional `action`, and optional `disabled_seconds`. `primary` is the filled
confirm button and `secondary` the text button beside it.

| What happens | The dialog |
|---|---|
| a button without an action is tapped | closes |
| a button with an action is tapped, nothing tracks actions | dispatches it and closes |
| the same under a [controller](#actions) | stays open, the button disabled (with a spinner after about 300 ms) while the action is `Running`; the other button stays usable |
| the action ends `Done` or `Idle` (including `NotHandled`) | closes |
| the action ends `Failed` | stays open and the button works again, so the user can retry |
| tap outside or back press, `dismissible` | closes and dispatches `on_dismiss` |
| tap outside or back press, not `dismissible` | stays; only the buttons close it |

- `disabled_seconds` disables a button for that long from when the dialog first appears and counts down in its
  label, such as `Retry (5)`, for example for a server's `Retry-After`. 0 or less means no wait; more than 600
  counts as 600.
- In a payload the dialog is shown while its node is there and takes no space in place. A lazy `list` with
  `spacing` still keeps a gap for its item, so put a dialog in a `column`.
- Once closed it stays closed for an equal dialog at the same position, also across a refetch; a dialog with
  any different value shows again. An action that decodes as unknown is never equal to a refetched one.
- The action is dispatched like any other, with the dialog as `ActionEvent.source`.

### Building one in the app

For errors the server cannot describe (the device is offline, or the response is plain text), build the dialog
from your own error mapping and show it with `BlueprintDialog`. It needs no `Blueprint`, registry or JSON, and
takes your own actions:

```kotlin
data object Reload : SduiAction
data object GoBack : SduiAction

fun dialogFor(error: LoadError) = SduiDialog(
    title = if (error is LoadError.Offline) "No connection" else "Something went wrong",
    message = error.userMessage,
    primary = SduiDialogButton("Retry", Reload, disabledSeconds = error.retryAfterSeconds),
    secondary = SduiDialogButton("Back", GoBack),
    dismissible = false,
)

@Composable
fun LoadErrorDialog(error: LoadError?, onReload: () -> Unit, onBack: () -> Unit, onClose: () -> Unit) {
    if (error == null) return
    BlueprintDialog(
        dialog = dialogFor(error),
        onDismissRequest = onClose,           // you own the visibility: clear the error here
        onAction = { action ->
            when (action) {
                Reload -> onReload()
                GoBack -> onBack()
            }
        },
    )
}
```

- `onDismissRequest` means the dialog wants to close; it stays on screen until you stop calling it.
- Make your actions data classes or objects, or `remember` the dialog: the countdown and the awaited action
  belong to one dialog value.
- To keep it open while a slow retry runs, wrap it in `ProvideSduiActions(controller)` and pass
  `onAction = { controller.onActionEvent(ActionEvent(it, dialog)) }`. Your handler then reports `Done` or
  `Failed`.

## Actions

`blueprint-actions` is an optional module with four more actions and a controller that follows each action
while the app handles it.

| `type` | Fields (**required** in bold) | Kotlin |
|---|---|---|
| `open_url` | **`url`** | `OpenUrlAction` |
| `submit` | **`target`**, `params` (string values) | `SubmitAction` |
| `set_state` | **`key`**, **`value`** (string, number, boolean, or `null` to remove) | `SetStateAction` |
| `api_call` | **`method`** `GET\|POST\|PUT\|PATCH\|DELETE`, **`endpoint`** (relative), `body` (object) | `ApiCallAction` |

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalUriHandler
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.actions.ActionResult
import io.github.ammaralghifary.blueprint.actions.OpenUrlAction
import io.github.ammaralghifary.blueprint.actions.ProvideSduiActions
import io.github.ammaralghifary.blueprint.actions.SduiActionController
import io.github.ammaralghifary.blueprint.actions.SubmitAction
import io.github.ammaralghifary.blueprint.actions.sduiActions
import io.github.ammaralghifary.blueprint.defaults.DefaultSduiRegistry
import io.github.ammaralghifary.blueprint.model.SduiScreen
import io.github.ammaralghifary.blueprint.registry.sduiRegistry
import io.github.ammaralghifary.blueprint.render.BlueprintRenderer

val blueprint = Blueprint(
    sduiRegistry {
        include(DefaultSduiRegistry)
        sduiActions()                                     // open_url, submit, set_state, api_call
    },
)

@Composable
fun ActionScreen(
    screen: SduiScreen,
    isAllowed: (String) -> Boolean,                       // your check for a server-sent URL
    send: suspend (SubmitAction) -> Boolean,              // your networking
    report: (Throwable) -> Unit = {},                     // told when the handler throws
) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val controller = remember {
        SduiActionController(
            scope,
            handler = { event ->
                when (val action = event.action) {
                    is OpenUrlAction ->
                        if (isAllowed(action.url)) {
                            uriHandler.openUri(action.url)
                            ActionResult.Done
                        } else {
                            ActionResult.Failed
                        }
                    is SubmitAction -> if (send(action)) ActionResult.Done else ActionResult.Failed
                    else -> ActionResult.NotHandled       // `set_state` is then stored for you
                }
            },
            onHandlerError = { _, error -> report(error) },
        )
    }
    ProvideSduiActions(controller) {
        BlueprintRenderer(screen, blueprint, onActionEvent = controller::onActionEvent)
    }
}
```

**Your handler has the final say, and the library does nothing outside the app.** It never navigates, opens a
URL or sends data itself (`api_call` goes through your executor). Check a server-sent URL before you open it.

| What happens | Status of the action |
|---|---|
| dispatched | `Running`; the handler is started. An equal action dispatched meanwhile is not handled again |
| handler returns `Done` or `Failed`, or throws (`Failed`, and `onHandlerError` is told) | kept until it is dispatched again or `controller.reset()` |
| handler returns `NotHandled` for `set_state` | the controller stores the value; `Done` |
| handler returns `NotHandled` for anything else, including an unknown action | `Idle`; nothing happens |
| the controller's scope is cancelled | `Idle` |

- While an action is `Running`, a stock `button`, `card` or [dialog](#dialogs) button that carries it is
  disabled, and a button shows a small progress indicator if it is still running after about 300 ms.
- Actions that are equal share one status: two buttons with the same
  action are busy together. Make your own action classes data classes.
- `set_state` writes flat keys into one store per controller, which is not persisted. Your own components read
  it with `LocalSduiActionContext.current?.stateValue("key")`; no stock component does. `controller.setState`
  and `controller.stateValues` are the host's side of it.
- `reset()` forgets finished statuses. It leaves running actions and the stored state alone.
- `onAction` on `BlueprintRenderer` is still called for every dispatch. Handle each action in one place, the
  handler or `onAction`, not both.
- Without a controller nothing changes: actions reach your callbacks as before and have no status.
- **Privacy:** URLs, params, keys and values are payload text. These actions leave them out of
  `toString()`, and the library logs nothing.

### API calls and patching

Build the controller with your `Blueprint` and an executor. The executor owns the base URL, credentials and
headers.

```kotlin
SduiActionController(
    scope,
    handler = { ActionResult.NotHandled },   // anything but NotHandled for api_call skips the executor
    blueprint = blueprint,
    executor = { call -> api.send(call.method, call.endpoint, call.body) }, // returns SduiApiResponse
    onApiError = { _, response -> if (response.status == 401) signOut() },
)
```

A 2xx answer may replace nodes, wherever they are on the screen:

```json
{ "patch": [ { "id": "favorite_550", "node": { "type": "icon_button", "id": "favorite_550", "icon": "favorite",
  "content_description": "Remove from favorites",
  "action": { "type": "api_call", "method": "DELETE", "endpoint": "api/favorite/550" } } } ] }
```

- The node must carry the entry's `id` and have the type of the node it replaces, or the old node stays and
  `onPatchRejected` is told. An unknown `id` does nothing.
- Your own components can be patched when they implement `SduiIdentifiable`.
- Patches live in the controller. Call `controller.clearPatches()` when you load a screen; answers still on
  their way are then dropped.
- Any other status patches nothing and fails the action.
- Entries of one response do not apply inside each other's new nodes: a child patched together with its parent
  does not show in the new parent, so put the new child inside the parent's node.
- An `endpoint` may not contain `%25`, so a literal percent sign is refused.
- Nodes nested more than 100 deep are not rendered.

**Lists in unbounded space:** a lazy `list` needs bounded room on its scroll axis. Inside a `column` with
`"scrollable": true`, or inside another list's item, it renders as a plain stack instead (every item is
composed, not just the visible ones), so prefer `column` for short content and `list` for long content.

## Examples

```json
{ "type": "text", "text": "Your order", "style": "headline",
  "modifier": { "text_color": "#00695C", "font_weight": 700 } }
{ "type": "image", "url": "https://example.com/a.png", "content_description": "Banner", "scale": "crop",
  "modifier": { "width": { "type": "fill" }, "height": { "type": "exact", "value": 140 } } }
{ "type": "button", "text": "Track", "variant": "outlined",
  "action": { "type": "navigate", "destination": "tracking" } }
{ "type": "card", "action": { "type": "navigate", "destination": "item/1" },
  "children": [ { "type": "text", "text": "Espresso beans" } ] }
{ "type": "row", "arrangement": "space_between", "children": [
  { "type": "text", "text": "Subtotal", "modifier": { "weight": 1 } },
  { "type": "text", "text": "$48.00" } ] }
{ "type": "list", "orientation": "horizontal", "spacing": 8, "children": [ … ] }
{ "type": "spacer", "size": 12 }
{ "type": "divider", "thickness": 1, "color": "#CFD8DC" }
```

A complete payload: `defaults/src/jvmSharedTest/resources/stock_screen.json`.

## Schema

A JSON Schema and TypeScript types for everything on this page, for the team writing the server, are in
[`schema/`](schema/README.md). They are stricter than the library on purpose; the README lists where.

## Tolerant decoding

Decoding is tolerant by contract, so a newer server can talk to an older app:

- Unknown fields are ignored.
- A node whose `type` is not registered, or whose fields do not fit its model, becomes an
  `UnknownComponent` (or `UnknownAction`) holding its raw JSON. Only that node degrades; its siblings and
  parents still decode and render. In debug builds on Android and iOS the default fallback draws a labelled
  placeholder; in release builds, and always on desktop, it draws nothing.
- `decodeScreen` never throws, whatever the input: malformed JSON, a non-object root, a missing `body` or
  extreme nesting all return a screen whose body is an `UnknownComponent` with `error` set.

Because release builds draw nothing for a broken node, [`onDecodeError`](#callbacks) is how you find out.

Render-time exceptions inside a component you wrote are not isolated; only decoding is.

## Callbacks

Blueprint tells the host what happened. All of these are optional.

```kotlin
val blueprint = Blueprint(
    registry,
    onDecodeError = { error -> log("${error.kind}: ${error.message}") },   // each tolerated problem
    onDecoded = { screen, errors -> log("${screen.id}: ${errors.size} problems") },  // once per decodeScreen
)

BlueprintRenderer(
    screen, blueprint,
    onActionEvent = { event -> navigate(event.action, from = event.source) },  // which component fired it
    onAction = { action -> navigate(action) },                                // the action alone
)
```

- Each `DecodeError` has a `kind`, the node `type`, a `message` and the node's `raw` JSON.
- `onDecodeError` fires once per tolerated problem (an unregistered type, invalid fields, a dropped
  modifier, an unreadable payload) after `decodeScreen` finishes. A node reported by a failed attempt is
  not reported again by its retry.
- `onDecoded` fires once per `decodeScreen` call, after the `onDecodeError` calls, with the screen and
  that call's errors (an empty list for a clean payload). It also fires for an unreadable payload.
- `onActionEvent` receives an `ActionEvent(action, source)`; `source` is the component whose renderer
  dispatched the action, so a button in a card reports the button. When both action callbacks are set,
  `onActionEvent` runs first, then `onAction`. Stock components and your own both report their source
  without any extra code, as long as they call `scope.dispatch`.
- A callback that throws is swallowed; it can never make `decodeScreen` throw.
- **Privacy:** the screen, `DecodeError.raw`, `ActionEvent.action` and `ActionEvent.source` carry payload
  text. `DecodeError.message` and `toString()` of `DecodeError` and `ActionEvent` do not, so log those and
  keep the objects out of analytics and crash reporters.

## Non-goals

Icons, forms and inputs, server-driven reading of state, grids, tabs, bottom bars, theming tokens, and KSP
codegen for custom components.
