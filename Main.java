import java.util.*;

public class Main {

    enum Op {
        PUSH, POP, ADD, SUB, MUL,
        LOAD, STORE,
        JMP, JZ, CALL, RET,
        NEW_OBJ, SET_FIELD, GET_FIELD,
        PRINT, HALT
    }

    static class BytecodeInst {
        Op op;
        int operand;

        BytecodeInst(Op op, int operand) {
            this.op = op;
            this.operand = operand;
        }
    }

    static class Assembler {
        static List<BytecodeInst> assemble(String source) {
            Map<String, Integer> labels = new HashMap<>();
            List<String[]> cleanLines = new ArrayList<>();

            for (String line : source.split("\n")) {
                line = line.split(";")[0].trim();
                if (line.isEmpty()) continue;
                if (line.endsWith(":")) {
                    labels.put(line.substring(0, line.length() - 1).trim(), cleanLines.size());
                } else {
                    cleanLines.add(line.split("\\s+"));
                }
            }

            List<BytecodeInst> code = new ArrayList<>();
            for (String[] tokens : cleanLines) {
                Op op = Op.valueOf(tokens[0].toUpperCase());
                int operand = 0;
                if (tokens.length > 1) {
                    String arg = tokens[1];
                    operand = labels.containsKey(arg) ? labels.get(arg) : Integer.parseInt(arg);
                }
                code.add(new BytecodeInst(op, operand));
            }
            return code;
        }
    }

    static class HeapObject {
        int id;
        boolean marked = false;
        int primitiveValue = 0;
        HeapObject refField = null;

        HeapObject(int id) {
            this.id = id;
        }
    }

    static class Value {
        boolean isRef;
        int intVal;
        HeapObject refVal;

        static Value ofInt(int v) {
            Value val = new Value();
            val.isRef = false;
            val.intVal = v;
            return val;
        }

        static Value ofRef(HeapObject obj) {
            Value val = new Value();
            val.isRef = true;
            val.refVal = obj;
            return val;
        }
    }

    static class CallFrame {
        int returnAddress;
        Value[] locals = new Value[8];

        CallFrame(int returnAddress) {
            this.returnAddress = returnAddress;
            Arrays.fill(locals, Value.ofInt(0));
        }
    }

    static class VirtualMachine {
        List<BytecodeInst> program;
        Deque<Value> operandStack = new ArrayDeque<>();
        Deque<CallFrame> callStack = new ArrayDeque<>();
        List<HeapObject> heap = new ArrayList<>();

        int ip = 0;
        int nextObjId = 1;
        int gcThreshold = 4;
        int gcCycles = 0;

        VirtualMachine(List<BytecodeInst> program) {
            this.program = program;
            this.callStack.push(new CallFrame(-1));
        }

        void run() {
            System.out.println("=== JCore-VM: Stack Virtual Machine & Mark-and-Sweep GC ===\n");
            while (ip >= 0 && ip < program.size()) {
                BytecodeInst inst = program.get(ip++);
                CallFrame frame = callStack.peek();

                switch (inst.op) {
                    case PUSH:
                        operandStack.push(Value.ofInt(inst.operand));
                        break;
                    case POP:
                        operandStack.pop();
                        break;
                    case ADD: {
                        int b = operandStack.pop().intVal;
                        int a = operandStack.pop().intVal;
                        operandStack.push(Value.ofInt(a + b));
                        break;
                    }
                    case SUB: {
                        int b = operandStack.pop().intVal;
                        int a = operandStack.pop().intVal;
                        operandStack.push(Value.ofInt(a - b));
                        break;
                    }
                    case MUL: {
                        int b = operandStack.pop().intVal;
                        int a = operandStack.pop().intVal;
                        operandStack.push(Value.ofInt(a * b));
                        break;
                    }
                    case STORE:
                        frame.locals[inst.operand] = operandStack.pop();
                        break;
                    case LOAD:
                        operandStack.push(frame.locals[inst.operand]);
                        break;
                    case JMP:
                        ip = inst.operand;
                        break;
                    case JZ:
                        if (operandStack.pop().intVal == 0) ip = inst.operand;
                        break;
                    case CALL: {
                        Value arg = operandStack.pop();
                        CallFrame newFrame = new CallFrame(ip);
                        newFrame.locals[0] = arg;
                        callStack.push(newFrame);
                        ip = inst.operand;
                        break;
                    }
                    case RET: {
                        Value retVal = operandStack.pop();
                        CallFrame finished = callStack.pop();
                        ip = finished.returnAddress;
                        operandStack.push(retVal);
                        break;
                    }
                    case NEW_OBJ: {
                        if (heap.size() >= gcThreshold) {
                            runGarbageCollector();
                        }
                        HeapObject obj = new HeapObject(nextObjId++);
                        heap.add(obj);
                        System.out.println("[HEAP] Allocated Object#" + obj.id + " (Heap size: " + heap.size() + ")");
                        operandStack.push(Value.ofRef(obj));
                        break;
                    }
                    case SET_FIELD: {
                        Value val = operandStack.pop();
                        HeapObject target = operandStack.peek().refVal;
                        if (inst.operand == 0) {
                            target.primitiveValue = val.intVal;
                        } else {
                            target.refField = val.refVal;
                        }
                        break;
                    }
                    case GET_FIELD: {
                        HeapObject target = operandStack.pop().refVal;
                        if (inst.operand == 0) {
                            operandStack.push(Value.ofInt(target.primitiveValue));
                        } else {
                            operandStack.push(Value.ofRef(target.refField));
                        }
                        break;
                    }
                    case PRINT: {
                        Value top = operandStack.peek();
                        if (top.isRef) {
                            System.out.println("[VM OUTPUT] Object#" + top.refVal.id + " (val=" + top.refVal.primitiveValue + ")");
                        } else {
                            System.out.println("[VM OUTPUT] " + top.intVal);
                        }
                        break;
                    }
                    case HALT:
                        runGarbageCollector();
                        System.out.println("\n=== VM Halted Cleanly (Total GC Runs: " + gcCycles + ") ===");
                        return;
                }
            }
        }

        void runGarbageCollector() {
            gcCycles++;
            int before = heap.size();
            System.out.println("\n[GC #" + gcCycles + "] Heap threshold reached (" + before + " objects). Starting Mark-and-Sweep...");

            for (Value v : operandStack) {
                if (v.isRef && v.refVal != null) mark(v.refVal);
            }
            for (CallFrame frame : callStack) {
                for (Value local : frame.locals) {
                    if (local != null && local.isRef && local.refVal != null) mark(local.refVal);
                }
            }

            Iterator<HeapObject> it = heap.iterator();
            while (it.hasNext()) {
                HeapObject obj = it.next();
                if (!obj.marked) {
                    System.out.println("  -> Swept unreachable Object#" + obj.id);
                    it.remove();
                } else {
                    obj.marked = false;
                }
            }
            System.out.println("[GC #" + gcCycles + "] Completed. Live objects: " + heap.size() + " (Reclaimed: " + (before - heap.size()) + ")\n");
        }

        void mark(HeapObject obj) {
            if (obj == null || obj.marked) return;
            obj.marked = true;
            mark(obj.refField);
        }
    }

    public static void main(String[] args) {
        String assemblyCode =
            "; 1. Allocate two objects that reference each other (Cyclic Garbage)\n" +
            "NEW_OBJ\n" +
            "STORE 1\n" +
            "NEW_OBJ\n" +
            "STORE 2\n" +
            "LOAD 1\n" +
            "LOAD 2\n" +
            "SET_FIELD 1      ; Obj1.ref = Obj2\n" +
            "POP\n" +
            "LOAD 2\n" +
            "LOAD 1\n" +
            "SET_FIELD 1      ; Obj2.ref = Obj1 (Cycle created!)\n" +
            "POP\n" +
            "PUSH 0\n" +
            "STORE 1          ; Drop root reference to Obj1\n" +
            "PUSH 0\n" +
            "STORE 2          ; Drop root reference to Obj2 -> Both are now unreachable garbage\n" +
            "\n" +
            "; 2. Allocate live objects to trigger GC automatically\n" +
            "NEW_OBJ\n" +
            "PUSH 999\n" +
            "SET_FIELD 0\n" +
            "STORE 3          ; Keep Obj3 alive in local[3]\n" +
            "NEW_OBJ          ; Triggers GC! Sweeps Obj1 & Obj2 despite cyclic reference\n" +
            "POP\n" +
            "LOAD 3\n" +
            "PRINT            ; Prints Object#3 (val=999)\n" +
            "POP\n" +
            "\n" +
            "; 3. Execute Recursive Factorial(5) on Call Stack\n" +
            "PUSH 5\n" +
            "CALL factorial\n" +
            "PRINT            ; Prints 120\n" +
            "HALT\n" +
            "\n" +
            "factorial:\n" +
            "LOAD 0\n" +
            "JZ base_case\n" +
            "LOAD 0\n" +
            "LOAD 0\n" +
            "PUSH 1\n" +
            "SUB\n" +
            "CALL factorial\n" +
            "MUL\n" +
            "RET\n" +
            "base_case:\n" +
            "PUSH 1\n" +
            "RET\n";

        List<BytecodeInst> bytecode = Assembler.assemble(assemblyCode);
        VirtualMachine vm = new VirtualMachine(bytecode);
        vm.run();
    }
}
