# Security

This library reads untrusted inputs: baseline profile text and JAR files. It does not load classes from JARs, so the inspected bytecode is never executed, and it shortens the offending line in error messages to 200 characters. A class that ASM cannot read gives an `IOException` that names it. There is no limit on the size of a profile or a JAR: classes are read into memory one at a time, so limit the size of files from an untrusted source before using them. No network access is performed.
