# AI Agent Simulator

A discrete-event simulator, written in plain Java, of multiple agents that share an in-memory virtual file system. It demonstrates core operating system concepts: priority scheduling with preemption, reader-writer file locking, and deadlock prevention.

Each agent behaves like a process: it has an arrival time, a priority and a small program made of file operations. The agents are simulated and do not call any AI model.

This is a university project for an Operating Systems course.

## Features

- **Discrete-event simulation**: virtual time jumps from one event to the next, with no real waiting.
- **Priority scheduling**: a configurable number of execution slots, with preemption between operations.
- **Virtual file system**: real files and directories are mounted as read-only or read-write and loaded into memory. The originals are never modified.
- **File locking**: shared locks for reading, exclusive locks for writing and appending, and a strict FIFO wait queue.
- **Deadlock prevention**: a lock request that would create a cycle in the wait-for graph is rejected, with optional retries.
- **Random programs**: agent programs can be generated from a seed, so runs are reproducible.
- **Detailed report**: event log, Gantt chart, agent statistics, rejected locks and the final file system state.

The simulator has no external dependencies, and its JSON parser is part of the project. JUnit 4 is used only for the tests.

## Getting started

**Requirement:** JDK 10 or newer.

Compile from the project root:

```
javac -encoding UTF-8 -d out src/*.java src/model/*.java src/vfs/*.java src/configuration/*.java src/simulation/*.java
```

Run one of the examples:

```
java -cp out Main examples/02_deadlock_two_agents/config.json
```

To also save the report to a file, add its path as the second argument:

```
java -cp out Main <config.json> [output.txt]
```

> The report and error messages are in Serbian. If characters such as `č` or `š` look wrong in a Windows terminal, run `chcp 65001` first.

## Configuration

A simulation is described by a JSON file:

```json
{
  "settings": {
    "max_running_agents": 2,
    "operation_duration": 1,
    "max_lock_retries": 2,
    "random_seed": 7,
    "log_scheduling": true
  },
  "vfs": {
    "mounts": [
      { "source": "mount/shared", "target": "/shared", "mode": "ro" },
      { "source": "mount/work", "target": "/work", "mode": "rw" }
    ]
  },
  "agents": [
    { "name": "A1", "arrival": 0, "priority": 1, "program": "programs/a1.txt" },
    { "name": "A2", "arrival": 1, "priority": 2, "program": ["THINK 2", "THINK 1"] },
    { "name": "A3", "arrival": 2, "priority": 3, "program": { "random": { "operations": 8, "seed": 42 } } }
  ]
}
```

Relative paths are resolved from the directory that contains the configuration file.

### Settings

| Setting | Default | Description |
| --- | --- | --- |
| `max_running_agents` | unlimited | Number of agents that can run at the same time |
| `operation_duration` | `1` | Duration of every operation except `THINK` |
| `max_lock_retries` | `0` | How many times an agent retries a lock rejected because of a deadlock |
| `random_seed` | `0` | Base seed for random programs without their own `seed` |
| `log_scheduling` | `false` | Also log when an agent gets a slot again after waiting |

### Agents

| Field | Default | Description |
| --- | --- | --- |
| `name` | required | Unique agent name |
| `arrival` | `0` | Arrival time |
| `priority` | `0` | Priority, where a **lower number means a higher priority** |
| `program` | required | Path to a program file, an array of program lines, or a `random` object |

A `random` object needs `operations` (the number of operations to generate). It can also have a `seed` and a list of `paths` to use.

## Agent programs

A program has one operation per line. Text after `#` is a comment.

| Operation | Description |
| --- | --- |
| `THINK <duration>` | Work for the given time without using files |
| `OPEN <path> <read\|write\|append> as <handle>` | Lock and open a file |
| `READ <handle>` | Read the file content |
| `WRITE <handle> "<data>"` | Replace the file content |
| `APPEND <handle> "<data>"` | Add data to the end of the file |
| `CLOSE <handle>` | Close the handle and release its lock |

Example:

```
OPEN /work/a.txt append as out   # creates the file if it does not exist
APPEND out "hello\n"
CLOSE out
```

## How it works

- **Scheduling:** an operation is never interrupted. When it ends, free slots go to the agents with the best priority, so a running agent can be preempted at that point. Ties are broken by arrival time, then by name.
- **Locking:** several agents can read a file at the same time, but a writer needs it exclusively. New requests wait behind those already queued, so readers cannot overtake a waiting writer.
- **Deadlocks:** before an agent starts waiting, the simulator checks whether that would close a cycle in the wait-for graph. If it would, the lock is rejected. The agent then retries, if retries are configured, or skips the operation and continues.
- **Cleanup:** when an agent finishes, its open files are closed automatically.

## Examples

Each folder in `examples/` contains a configuration, its input files and the expected `output.txt`.

| Example | Demonstrates |
| --- | --- |
| `01_preemption` | An urgent agent preempting a background agent |
| `02_deadlock_two_agents` | Preventing a deadlock between two agents |
| `03_deadlock_three_agents` | Preventing a three-agent cycle, with retries |
| `04_readers_and_writer` | Shared reading, a waiting writer and read-only violations |
| `05_random_programs` | Reproducible, randomly generated programs |

Part of the report for `02_deadlock_two_agents`, where `idle` marks an empty slot:

```
[2] A1 OPEN /work/b.txt write as b -> blokiran, čeka A2
[2] A2 OPEN /work/a.txt write as a -> odbijeno, nastao bi ciklus A1 -> A2 -> A1
...
=== Gantova karta ===
slot_1: [0,2] A1 | [2,4] idle | [4,6] A1
slot_2: [0,4] A2 | [4,6] idle
```

Here `A1` is blocked waiting for `A2`, and the request from `A2` is rejected because it would create the cycle `A1 -> A2 -> A1`.

## Project structure

```
src/
  Main.java         Entry point
  configuration/    JSON parser, configuration, program parser and random generator
  model/            Agents and operations
  simulation/       Scheduler, wait-for graph, event log, Gantt chart and report
  vfs/              Virtual file system and file locks
test/               JUnit 4 tests
examples/           Ready-to-run simulations
```

## Running the tests

Open the project in IntelliJ IDEA, which picks up the included module file. If JUnit 4.13.1 is reported as missing, let the IDE download it. Then right-click the `test` folder and choose **Run 'All Tests'**.
