# LHM Pay for Treatment (Applied Software Engineering, CP6UA19O, Assignment 2)

Java implementation of the "Pay for Treatment" use case for LH Medical Company (LHM), built as an Apache NetBeans (Ant) project.
It contains the Bridge-pattern billing and payment design, the OCL business rules (BR1 to BR16) enforced in code, and a JUnit test suite of 101 tests.

Student: Helen Moncy Abraham (33151127)

## Requirements
- JDK 17 or later
- Apache NetBeans (any recent version). No other library is needed to run the program; JUnit 4.13.2 and Hamcrest 1.3 are included in `lib/`.

## Open and run in NetBeans
1. File > Open Project, choose this folder (the one with `nbproject`), Open Project.
2. Run the demonstration: Run > Run Project (F6). Main class: `lhm.app.Main`.
3. OCL rules demonstration: right-click `lhm.app.OclDemo` > Run File.
4. Tests: right-click the project > Test (Alt+F6). Expected: 101 tests pass.
   For one line per test: right-click `test/lhm/SuiteRunner.java` > Run File.

## Layout
- `src/lhm/` application code: `util`, `model`, `payment`, `billing`, `service`, `data`, `app`
- `test/lhm/` JUnit tests, fixtures and `SuiteRunner`
- `lib/` JUnit and Hamcrest jars
- `nbproject/`, `build.xml`, `manifest.mf` NetBeans project files
