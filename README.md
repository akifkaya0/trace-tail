<picture>
  <source media="(prefers-color-scheme: dark)" srcset="src/main/resources/META-INF/pluginIcon_dark.svg">
  <img align="right" width="96" height="96" src="src/main/resources/META-INF/pluginIcon.svg" alt="Trace Tail logo">
</picture>

# Trace Tail

English | [Türkçe](README.tr.md)

[![JetBrains Marketplace](https://img.shields.io/jetbrains/plugin/v/34886?label=JetBrains%20Marketplace)](https://plugins.jetbrains.com/plugin/34886)
[![Downloads](https://img.shields.io/jetbrains/plugin/d/34886)](https://plugins.jetbrains.com/plugin/34886)

An IntelliJ IDEA plugin that shows the logs of the applications you run from the IDE as a live,
trace-grouped view. The logs do not arrive as one long stream but gathered by the request they
belong to: each request is a single line; selecting it shows its log lines beside it, nested by
`trace.id`, `span.id` and `parent.id`. So for a request that passes through several applications,
you can see at a glance which steps it took, which step started which, and where it failed.

![The Tree tab: one row per request, and the selected failed request open in Steps, with its first line's JSON beside it](docs/images/tree-steps.png)

## Features

- **One row per request**, with its line count, outcome, duration and the number of `WARN` and
  `ERROR` lines; selecting it shows its steps beside it, nested by which step started which
- **A sequence diagram** of the selected request across apps, classes, queues and outside systems,
  which can be copied as Mermaid
- **A console of every line**, coloured per request; clicking a request's id fades the others out
- **A Trace Tail tab in each Run and Debug window**, showing only the requests that run took part in
- **Jump to Source** from a log line to the class that wrote it
- **No change to the application**: a Java agent adds itself to Logback or Log4j2 at run time

## Installation

1. In **Settings → Plugins → Marketplace**, search for **Trace Tail** and click **Install**, or
   install it from its [JetBrains Marketplace page](https://plugins.jetbrains.com/plugin/34886).
2. Run a Java application from the IDE. Its logs show under **View → Tool Windows → Trace Tail**.

To install a build of this repository instead, run the `buildPlugin` Gradle task (Gradle tool
window → **trace-tail → Tasks → intellij platform → buildPlugin**), then in **Settings → Plugins**
click the gear icon, choose **Install Plugin from Disk…** and select
`build/distributions/trace-tail-1.6.0.zip`.

See [What the application needs](#what-the-application-needs) for the logging setups the agent
supports.

## The tool window

The tool window has three tabs that look at the same logs from three angles:

| Tab | Shows |
|---|---|
| Tree | One row per request. Beside it, the selected request's steps with the selected line's JSON and stack trace on their right (Steps), and the selected request as a sequence diagram (Sequence) |
| Flat | Every line in arrival order, as a console; stack trace frames link to the source |
| Raw | The JSON lines as received; useful to see exactly what the agent sent |

Each tab's status line counts what the tab shows: the Tree its requests and their lines, Flat and
Raw their lines. While the view is paused, it also shows how many lines are waiting. Hovering over
it shows the receiver's port, the connected apps and the limit of each run (see
[How many lines it keeps](#how-many-lines-it-keeps)).

### Tree

Each request is one row: its first line, then how many lines it has, its outcome and duration, how
many `WARN` and `ERROR` lines it has, and how many of its steps have no `END` line yet. Selecting
a row opens the request in **Steps** beside it: its lines, each step under the step that started
it, and on their right the JSON and stack trace of the line selected there, or with none, of the
request's first line. That JSON starts closed; **Show Line JSON** in the toolbar opens and closes it. A step folds with its arrow, a double click, or the Left and Right keys.
Only the selected requests are laid out line by line, so long requests do not slow the list down.
The IDE remembers where the dividers were dragged, and the Trace Tail tabs of later runs open the
same way.

Shift and Ctrl select several rows: several requests show one under the other in Steps, and
Sequence draws each of them; several lines in Steps show their JSON one under the other.
**Ctrl+C** copies the request ids of the selected rows, one per line.
**Show in Flat** in the context menu opens the Flat tab on the line, with its request focused.

**F4** or **Jump to Source** in the context menu opens the class that wrote the line
(`log.logger`). The agent sends no line number: finding it walks the thread's stack on every log
call, which makes each call 8 to 30 times slower.

### Sequence

The **Sequence** diagram beside the Tree draws the selected request as a flow of who called whom.
It has a lifeline for each app, for each class whose methods log `METHOD` steps or that a `LIFECYCLE` step
starts or stops (kept next to its app), and for the parties that write no lines: the user (who sends `HTTP_IN` and `WS_IN` and gets
`WS_OUT`), the scheduler, a queue, the LDAP system of `LDAP_OUT`, the mail system of `MAIL_OUT`, the
database of `DB_OUT`, the Hazelcast server of `HZ_OUT`, which also sends the map events of `HZ_IN`, and the outside systems an `HTTP_OUT` calls. An `HZ_EMBEDDED` call goes to
a Hazelcast inside the app, so its lifeline is drawn inside the app's box. Each call, return and note is a row in the order the lines were
written; hovering over a row shows its line as a tooltip. **Copy as Mermaid** copies the diagram as
text, ready to paste into a document or a pull request description. **Open in Window** opens the diagram in a
window of its own, which can be maximized or moved to another screen; it keeps showing the same requests while
others are selected.

![The Sequence tab: the selected request drawn across apps, classes and a queue](docs/images/tree-sequence.png)

### Flat

The **Flat** tab colours each line like the Tree, and gives warnings and errors, with their stack
traces, a tinted background. After its time and level, each line shows the first eight characters
of its request's id, in a colour of the request's own. Clicking that id focuses the request: the
lines of the other requests fade, until the id is clicked again.

![The Flat tab: every line in arrival order, each with its request's id in the request's own colour](docs/images/flat.png)

![The Flat tab with one request focused: the lines of the other requests fade, and its warnings have a tinted background](docs/images/flat-2.png)

### Raw

The **Raw** tab shows each line as the JSON the agent sent, so you can check which fields a line
carries.

![The Raw tab: the ECS JSON lines as received](docs/images/raw.png)

### Run and Debug windows

Each Run or Debug window also gets a **Trace Tail** tab once its run's first line arrives. It shows
only the requests that run took part in, with the lines the other apps wrote for them, so you keep
the rest of the request in view while you focus on one app. The run is matched by its process id,
which the agent sends as `process.pid`, so two runs of the same configuration each show their own
requests. A run window without tabs, such as a plain Run console, gets no tab.

### Toolbar

- pause the view; new lines are not lost but wait in the IDE until resumed
- clear the view: delete every line, of every run
- hide lines below a level for one app or all (for example, only `WARN` and above)
- **App**: hide the lines of an app by unchecking it
- **Action**: hide the lines of an action (`event.action`), such as `METHOD`, or the lines without
  one by unchecking **Lines without an action**. The lines inside a hidden step move up under the
  step that started it.

  These three filters hide the lines in every tab. A request's main step, the one no other step
  started, keeps its `START` and `END` lines, so a request that still shows keeps its first row; a
  request with no line left to show leaves the list.
- **Scroll to the End**: show the newest lines. A view scrolled to its end keeps following new
  lines; scrolling up stops it, so the lines being read stay in place.
- expand every step in Steps, or collapse them to each request's first steps
- turn **Soft-Wrap** on or off: wrapped, long lines continue on the next line in the Tree tab and the
  consoles; unwrapped, each stays on one line and the view scrolls sideways. The IDE remembers the
  choice.

## How it works

The plugin listens, for each open project, on a loopback port that only this computer can reach.
When a Java run configuration (Application, Spring Boot, …) is run or debugged, the plugin adds its
agent to the JVM:

```
-javaagent:<plugin folder>/agent/trace-tail-agent.jar=<port>,<run configuration name>
```

The agent waits until the application's Logback or Log4j2 starts, then adds an appender to its root
logger. The appender sends each log event as one
[ECS](https://www.elastic.co/guide/en/ecs-logging/java/current/setup.html) JSON line to the port.
All of this happens at run time: the application needs no added dependency and no change to its
logging configuration.

## What the application needs

The application logs through Logback 1.2 or later, or Log4j2 2.17 or later, and runs on Java 8 or
later. The agent's tests run it on Logback 1.2.13 and 1.5.20, Log4j2 2.17.2 and 2.24.3, and
Spring Boot 3.5 on either of them, all on Java 21.

The application's own logger levels decide which events are sent, as for its console; a line that a
logger's level drops does not reach Trace Tail either. A filter put only on the console appender,
however, does not affect Trace Tail. For example, lines hidden from the console by Spring Boot's
`logging.threshold.console` still show in Trace Tail. A logger with additivity turned off (one that
does not pass its events on to the root logger) sends nothing, because the appender sits on the
root logger.

The agent writes these as separate fields under their own names:

- the thread context (MDC) entries
- SLF4J 2's key-value pairs, as in `log.atInfo().addKeyValue("phase", "START")`
- a Log4j2 map message's entries; its `message` entry becomes the message

So the ids that identify a request must be in the thread context as `trace.id` and `span.id`. When
Spring Boot's tracing is used, Micrometer puts them there as `traceId` and `spanId`; the view
accepts those names too.

The agent hooks into Logback through the `logback.statusListenerClass` system property. If the
application sets that property itself, the agent has no place to hook in and its Logback lines are
not sent.

## What the view reads

| Field | Use |
|---|---|
| `@timestamp`, `log.level`, `message`, `service.name` | Every line |
| `process.pid` | Tells the runs apart; see [How many lines it keeps](#how-many-lines-it-keeps) |
| `trace.id`, `span.id` | Groups the lines by request; a line without `trace.id` shows only in the Flat and Raw tabs |
| `parent.id` or `parentId` | Nests a step under the step that started it |
| `event.action` | The event's name, such as `HTTP_IN`; a line without it shows its message instead |
| `phase` | Marks a step's start (`START`) or end (`END`) |
| `user.id` | The user who made the request |

A step's row shows its outcome (`outcome`, `status`) and the time between its `START` and `END`.
Every other field is shown as `key=value`.

## How many lines it keeps

### The limit of each run

Each run, one process started from the IDE, keeps as much text as its Run console would: the limit
set under **Settings | Editor | General | Console**, 1,024 KB unless it was changed. The default is
enough. The text counted is what the line takes in the Flat tab, its stack trace included. The lines
that the filters hide count too: they are kept, so that a changed filter shows them again.
When the console keeps everything, a run keeps 20,000 KB. The setting is read on every update, so a
change applies without a restart.

When a run passes its limit, its oldest line goes:

- If the line belongs to a request, the whole request goes: the lines every app wrote for it, from
  all three tabs.
- If not, only that line goes.

A request that got a line in the last 30 seconds is still going on, so only its oldest lines go.
Its row in the Tree then says *older lines dropped*. A `START` line never goes alone, though: when
it is the oldest, the whole request goes.

All runs together keep at most 50,000 lines. Past that, the run that holds the most lines loses its
oldest request, by the same rules. The status line then says *limit reached*, and its tooltip says
which app is losing lines.

A request keeps at most 5,000 lines in the Tree; past that, it drops its oldest lines there, a tenth
at a time. The lines inside its steps go first, except the newest 500, so every step keeps its
`START` and `END` lines. When that is not enough, its oldest finished steps go. Its row then says
*older lines dropped*, and its `WARN` and `ERROR` counts still include those lines.

### Rerun, closing a tab and Clear All

- **Rerun**, when it reuses the run's tab, and **closing** a Run or Debug tab delete the lines of
  that run only; the lines other runs wrote for the same requests stay. Lines the old run still
  sends are dropped, and so are the lines it sent while the view was paused.
- **Clear All** in the run's console deletes the lines that run sent so far. The lines it sends
  next come in as usual.
- **Stop** deletes nothing.
- **Clear** in the Trace Tail toolbar deletes every line.

An application's logging never waits on the IDE; the application does not slow down even if the
IDE does, or closes. The agent sends from its own thread and keeps at most 10,000 unsent lines; the
plugin reads each connection on its own thread and keeps at most 20,000 unread lines. Both drop the
oldest line when full. If the IDE closes while the application keeps running, the agent drops the
lines without a message.

## Requirements

- IntelliJ IDEA 2026.2 or later, with the bundled Java plugin
- To build: nothing else. Gradle downloads the IntelliJ IDEA version set in `gradle.properties`
  (`platformVersion`) and, if the machine has none, a Java 25 toolchain.

## Running from source

Open the project in IntelliJ IDEA and run the `runIde` Gradle task. A separate sandbox IDE starts
with the plugin installed; the view is under **View → Tool Windows → Trace Tail**. The sandbox IDE
opens the `sample` folder, three small applications to try the plugin with; see
[sample/README.md](sample/README.md). Once you run a Java application in this IDE, its logs start
showing in the view. The screenshots above were taken with these applications.

The agent is the `agent` subproject. The build puts its jar in the plugin's `agent` folder, outside
the plugin's class path, so the agent is loaded only into the JVM of the application being run, not
into the IDE.

The plugin's tests are the root project's `test` task. The requests in `src/test/resources/requests`
are written as the agent sends their lines. The tests read them into the view's model and check the
steps, the filters, the limits and the Sequence tab's Mermaid text. Another test sends lines to the
plugin's port over sockets.

The agent's tests are the `agent` subproject's `test` task. Each test starts a small application in
its own JVM with the agent, on one of the logging setups in
[What the application needs](#what-the-application-needs), and checks the lines that reach its port.

## License

[MIT](LICENSE)
