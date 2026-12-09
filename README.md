# Blueprint

Server-driven UI for Compose Multiplatform (Android, desktop, iOS): your backend sends a screen as JSON and
Blueprint renders it natively. You do the fetching. The API may still change before 1.0.

## Install

From Maven Central (`mavenCentral()` and `google()` in your repositories):

```kotlin
val blueprint = "0.7.0"
dependencies {
    implementation("io.github.ammaralghifary:blueprint-core:$blueprint")
    implementation("io.github.ammaralghifary:blueprint-defaults:$blueprint") // optional: stock components
    implementation("io.github.ammaralghifary:blueprint-actions:$blueprint")  // optional: more actions
}
```

## Use it

An Android example; everything except `Log` and `setContent` is the same on every platform.

```kotlin
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.defaults.DefaultSduiRegistry
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiModifier
import io.github.ammaralghifary.blueprint.registry.sduiRegistry
import io.github.ammaralghifary.blueprint.render.BlueprintRenderer
import kotlinx.serialization.Serializable

// A component of your own: a model for the JSON, and a renderer for it.
@Serializable
data class Banner(val text: String, override val modifier: SduiModifier? = null) : SduiComponent

val blueprint = Blueprint(
    sduiRegistry {
        include(DefaultSduiRegistry)                      // the stock pack, or leave it out
        component<Banner>("banner") { c, mod, _ ->        // "banner" is the JSON `type`
            Text(c.text, mod)                             // `mod` already has the server's modifier applied
        }
    },
    onDecodeError = { Log.w("Blueprint", "${it.kind}: ${it.message}") },   // optional
)

val screen = blueprint.decodeScreen(jsonFromYourServer)   // never throws

setContent {
    BlueprintRenderer(
        screen,
        blueprint,
        onActionEvent = { event -> /* event.action, and event.source: the component that fired it */ },
    )
}
```

A payload for the registry above:

```json
{ "screen_id": "welcome", "body": { "type": "column", "children": [
  { "type": "text", "text": "Hello", "style": "headline" },
  { "type": "banner", "text": "Server-driven, native Compose" },
  { "type": "button", "text": "Continue", "action": { "type": "navigate", "destination": "home" } }
] } }
```

## What you get

- [Stock components](docs/components.md#vocabulary): text, image (aspect ratio, shape, fallback), button, card, layouts, list (content padding), dialog, icons, gradient.
- [Theme colour roles](docs/components.md#colours) such as `"@on_surface"`, once you wrap your content in
  `ProvideMaterialColorRoles`.
- [Actions](docs/components.md#actions): `open_url`, `submit`, `set_state` and `api_call`, with running and
  failed states. Your handler decides what happens; the library never opens or sends anything.
- [Node ids and patching](docs/components.md#api-calls-and-patching): an `api_call` answer can replace nodes by
  `id`. A [top bar](docs/components.md#top-bar) stays put above a scrolling body.
- [Tolerant decoding](docs/components.md#tolerant-decoding): `decodeScreen` never throws, and a node it cannot
  use degrades alone.

Payloads can carry user data: see [privacy](docs/components.md#callbacks) before logging them.

## Compatibility

| | Minimum |
|---|---|
| Platforms | Android, desktop (JVM), `iosArm64`, `iosSimulatorArm64` |
| Kotlin | 2.3 |
| Compose | Multiplatform 1.11.1 (Android: androidx 1.11.2) |
| Android | `minSdk` 23, `compileSdk` 35, AGP 8.6 |

## Documentation

- [Components and payloads](docs/components.md), with the [JSON Schema and TypeScript types](docs/schema/README.md)
- [Modules and compatibility details](docs/compatibility.md)
- [Changelog](CHANGELOG.md) and [contributing](CONTRIBUTING.md)
- `app/` is a small sample app.

## License

Apache License 2.0, see [LICENSE](LICENSE). Copyright 2026 Ammar Al Ghifary.
