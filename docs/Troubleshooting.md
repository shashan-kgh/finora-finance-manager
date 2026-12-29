# Troubleshooting and limitations

[FINORA](../README.md) · [User guide](Usage.md)

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| Windows launcher cannot find Java, Maven or Tomcat | Check the [Windows paths](Usage.md#windows). Each variable should point to the folder containing `bin`. |
| Terminal cannot find `mvn` | Add Maven’s `bin` folder to your PATH, open a new terminal and run `mvn -version`. |
| Build fails | Check that Maven reports Java 17 or newer. Run `mvn clean package` from the folder containing `pom.xml` and check the first error. |
| Port 8080 is busy | Check whether [FINORA](http://localhost:8080/finora/) is already running. Stop the previous Tomcat instance before restarting it. |
| Browser shows 404 | Check that `finora.war` is in Tomcat’s `webapps` folder. Look in Tomcat’s `logs` folder for startup errors. |
| Demo login fails | Check that you [loaded the sample data](Usage.md#demo-accounts) into the same database Tomcat uses. |
| Records seem to be missing | Check the launch folder and `-Dfinora.db.path` before creating or importing data. [Back up](Usage.md#back-up-your-data) existing files first. |
| Changes do not appear | The Windows launcher opens an existing instance if available. Stop Tomcat and [start FINORA again](../README.md#compile-and-run) to rebuild it. |

## Limitations

FINORA runs locally. Each installation uses its own SQLite file. Records do not sync between computers, and cloning the repository does not restore personal data.