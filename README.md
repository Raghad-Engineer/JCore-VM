# JCore-VM: Custom Stack Virtual Machine and Garbage Collector

## Overview
JCore-VM is a complete virtual machine and two-pass assembler implemented from scratch in Java. It compiles custom assembly code with labels into compact bytecode, executes recursive function calls via call frames, and manages dynamic memory using a Mark-and-Sweep Garbage Collector.

## Key Systems Features
1. Two-Pass Assembler: Resolves symbolic jump/call labels and translates custom assembly syntax into executable bytecode.
2. Stack-Based Execution Engine: Supports arithmetic operations, conditional branching, and recursive call stacks with isolated local variable frames.
3. Mark-and-Sweep Garbage Collector: Traces root references from the operand stack and active call frames to reclaim unreachable heap objects, safely collecting cyclic object graphs.

## Setup & Running on Windows (VS Code)
1. Open the JCore-VM folder in Visual Studio Code.
2. Compile the virtual machine in the terminal:
   javac Main.java
3. Run the VM:
   java Main

## Future Improvements
- Add Just-In-Time (JIT) compilation for hot bytecode loops.
- Implement a Generational Garbage Collector with Eden and Survivor spaces.
