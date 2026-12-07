(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;
  var types = runtime.javaTypes;
  var JavaThrowable = runtime.JavaThrowable;

  var STATIC = 0x0008;
  var ABSTRACT = 0x0400;
  var NATIVE = 0x0100;

  function f32(value) { return Math.fround(value); }

  function doubleToInt(value) {
    if (Number.isNaN(value)) return 0;
    if (value >= 2147483647) return 2147483647;
    if (value <= -2147483648) return -2147483648;
    return Math.trunc(value) | 0;
  }
  function doubleToLong(value) {
    if (Number.isNaN(value)) return 0n;
    if (value >= 9223372036854775807) return 9223372036854775807n;
    if (value <= -9223372036854775808) return -9223372036854775808n;
    return BigInt(Math.trunc(value));
  }
  function javaCompare(a, b) {
    return a < b ? -1 : (a > b ? 1 : 0);
  }

  runtime.JavaRuntime.prototype.findExceptionHandler = function (classFile, code, pc, exception) {
    if (!code || !code.exceptions) return -1;
    for (var i = 0; i < code.exceptions.length; i++) {
      var entry = code.exceptions[i];
      if (pc >= entry.start && pc < entry.end) {
        if (entry.catchType === 0) return entry.handler;
        var className = runtime.constantClassName(classFile, entry.catchType);
        if (this.isInstance(exception, className)) return entry.handler;
      }
    }
    return -1;
  };

  runtime.JavaRuntime.prototype.execute = function (ownerInfo, method, receiver, args) {
    if (this.callDepth === 0) this.instructionCount = 0;
    if (this.callDepth >= this.limits.maxCallDepth) {
      throw new Error('Call depth limit exceeded in ' + ownerInfo.name + '.' + method.name);
    }
    if (!method.code) {
      return this.invokeHostByName(ownerInfo, method.name, method.descriptor, receiver, args || []);
    }
    this.callDepth++;
    try {
      return this.executeCode(ownerInfo, method, receiver, args || []);
    } finally {
      this.callDepth--;
    }
  };

  runtime.JavaRuntime.prototype.executeCode = function (ownerInfo, method, receiver, args) {
    var classFile = ownerInfo.classFile;
    var code = method.code;
    if (!method.__decoded) {
      method.__decoded = runtime.decodeBytecode(code.bytes);
      runtime.validateExceptionTable(code, method.__decoded);
      var offsets = Object.create(null);
      for (var i = 0; i < method.__decoded.length; i++) {
        offsets[method.__decoded[i].offset] = i;
      }
      method.__offsets = offsets;
    }
    var instructions = method.__decoded;
    var offsets = method.__offsets;

    var locals = new Array(code.maxLocals);
    var isStatic = (method.access & STATIC) !== 0;
    var slot = 0;
    if (!isStatic) {
      locals[slot++] = receiver;
    }
    var params = types.parseMethodDescriptor(method.descriptor).params;
    for (var p = 0; p < params.length; p++) {
      locals[slot] = args[p];
      slot += types.slotSize(params[p]);
    }

    var stack = [];
    var stackTypes = [];
    var pcIndex = 0;
    var self = this;

    function push(value, type) {
      if (stack.length >= code.maxStack) {
        self.throwJava('java/lang/StackOverflowError', 'Operand stack overflow in ' + method.name);
      }
      stack.push(value);
      stackTypes.push(type);
    }
    function pop() {
      if (stack.length === 0) throw new Error('Operand stack underflow in ' + method.name);
      stackTypes.pop();
      return stack.pop();
    }
    function popTyped() {
      if (stack.length === 0) throw new Error('Operand stack underflow in ' + method.name);
      var type = stackTypes.pop();
      return { value: stack.pop(), type: type };
    }
    function popRef() {
      var value = pop();
      if (value === null || value === undefined) self.throwJava('java/lang/NullPointerException', method.name);
      return value;
    }
    function popInt() { return types.toInt(pop()); }
    function popLong() { return types.toLong(pop()); }
    function popFloat() { return f32(types.toNumber(pop())); }
    function popDouble() { return types.toNumber(pop()); }
    function local(index) {
      if (!Number.isInteger(index) || index < 0 || index >= code.maxLocals) {
        throw new Error('Local variable index out of range in ' + method.name + ': ' + index);
      }
      return locals[index];
    }
    function setLocal(index, value) {
      if (!Number.isInteger(index) || index < 0 || index >= code.maxLocals) {
        throw new Error('Local variable index out of range in ' + method.name + ': ' + index);
      }
      locals[index] = value;
    }
    function branch(target) {
      var next = offsets[target];
      if (next === undefined) throw new Error('Invalid branch target ' + target);
      pcIndex = next;
    }
    function arrayOf(value) {
      if (!value || !value.__javaArray) {
        self.throwJava('java/lang/NullPointerException', 'array operation');
      }
      return value;
    }
    function checkIndex(array, index) {
      if (index < 0 || index >= array.data.length) {
        self.throwJava('java/lang/ArrayIndexOutOfBoundsException', String(index));
      }
    }
    function ldc(index, wide) {
      var cp = classFile.constantPool[index];
      if (!cp) throw new Error('Invalid ldc constant ' + index);
      switch (cp.tag) {
        case 3: push(types.int32(cp.value), 'I'); break;
        case 4: push(f32(runtime.resolveConstant(classFile, index)), 'F'); break;
        case 5: push(runtime.resolveConstant(classFile, index), 'J'); break;
        case 6: push(runtime.resolveConstant(classFile, index), 'D'); break;
        case 7: push({ __javaClassObject: true, name: runtime.constantClassName(classFile, index) }, 'L'); break;
        case 8: push(runtime.resolveConstant(classFile, index).value, 'L'); break;
        case 15: push({ __methodHandle: runtime.resolveConstant(classFile, index) }, 'L'); break;
        case 16: push({ __methodType: runtime.resolveConstant(classFile, index).descriptor }, 'L'); break;
        default:
          self.throwJava('java/lang/UnsupportedOperationException', 'Unsupported ldc constant tag ' + cp.tag);
      }
    }
    function resolveRef(index) {
      return runtime.constantMember(classFile, index);
    }
    function invokeArgs(descriptor) {
      var parsed = types.parseMethodDescriptor(descriptor);
      var args = new Array(parsed.params.length);
      for (var ai = parsed.params.length - 1; ai >= 0; ai--) args[ai] = pop();
      return { parsed: parsed, args: args };
    }

    while (true) {
      if (this.instructionCount++ > this.limits.maxInstructions) {
        throw new Error('Instruction budget exceeded in ' + ownerInfo.name + '.' + method.name);
      }
      var instruction = instructions[pcIndex];
      if (!instruction) throw new Error('Program counter out of range in ' + method.name);
      var startPc = instruction.offset;
      try {
        var opcode = instruction.opcode;
        var operands = instruction.operands;

        if (opcode === 0) {
          pcIndex++;
        } else if (opcode === 1) {
          push(null, 'L'); pcIndex++;
        } else if (opcode >= 2 && opcode <= 8) {
          push(opcode - 3, 'I'); pcIndex++;
        } else if (opcode === 9 || opcode === 10) {
          push(BigInt(opcode - 9), 'J'); pcIndex++;
        } else if (opcode >= 11 && opcode <= 13) {
          push(f32(opcode - 11), 'F'); pcIndex++;
        } else if (opcode === 14 || opcode === 15) {
          push(opcode - 14, 'D'); pcIndex++;
        } else if (opcode === 16) {
          push((operands[0] << 24) >> 24, 'I'); pcIndex++;
        } else if (opcode === 17) {
          push(((operands[0] << 8) | operands[1]) << 16 >> 16, 'I'); pcIndex++;
        } else if (opcode === 18) {
          ldc(operands[0]); pcIndex++;
        } else if (opcode === 19) {
          ldc((operands[0] << 8) | operands[1]); pcIndex++;
        } else if (opcode === 20) {
          ldc((operands[0] << 8) | operands[1]); pcIndex++;
        } else if (opcode >= 21 && opcode <= 25) {
          var loadIndex = operands[0];
          var loadType = ['I', 'J', 'F', 'D', 'L'][opcode - 21];
          push(local(loadIndex), loadType); pcIndex++;
        } else if (opcode >= 26 && opcode <= 45) {
          var loadGroup = Math.floor((opcode - 26) / 4);
          var loadSlot = (opcode - 26) % 4;
          push(local(loadSlot), ['I', 'J', 'F', 'D', 'L'][loadGroup]); pcIndex++;
        } else if (opcode >= 46 && opcode <= 53) {
          var loadArrayIndex = popInt();
          var loadArray = arrayOf(pop());
          checkIndex(loadArray, loadArrayIndex);
          var loaded = loadArray.data[loadArrayIndex];
          if (opcode === 46 || opcode === 51) push(types.int32(loaded), 'I');
          else if (opcode === 47) push(types.toLong(loaded), 'J');
          else if (opcode === 48) push(f32(loaded), 'F');
          else if (opcode === 49) push(types.toNumber(loaded), 'D');
          else if (opcode === 50) push(loaded, 'L');
          else if (opcode === 52) push((loaded << 24) >> 24, 'I');
          else push(loaded & 0xffff, 'I');
          pcIndex++;
        } else if (opcode >= 54 && opcode <= 58) {
          setLocal(operands[0], pop()); pcIndex++;
        } else if (opcode >= 59 && opcode <= 78) {
          var storeGroup = Math.floor((opcode - 59) / 4);
          var storeSlot = (opcode - 59) % 4;
          setLocal(storeSlot, pop()); pcIndex++;
        } else if (opcode >= 79 && opcode <= 86) {
          var storeValue = pop();
          var storeArrayIndex = popInt();
          var storeArray = arrayOf(pop());
          checkIndex(storeArray, storeArrayIndex);
          if (opcode === 79 || opcode === 84) storeArray.data[storeArrayIndex] = types.int32(storeValue);
          else if (opcode === 80) storeArray.data[storeArrayIndex] = types.toLong(storeValue);
          else if (opcode === 81) storeArray.data[storeArrayIndex] = f32(storeValue);
          else if (opcode === 82) storeArray.data[storeArrayIndex] = types.toNumber(storeValue);
          else if (opcode === 83) storeArray.data[storeArrayIndex] = storeValue;
          else if (opcode === 85) storeArray.data[storeArrayIndex] = storeValue & 0xffff;
          else storeArray.data[storeArrayIndex] = storeValue & 0xffff;
          pcIndex++;
        } else if (opcode === 87) {
          pop(); pcIndex++;
        } else if (opcode === 88) {
          if (stackTypes.length === 0) throw new Error('Operand stack underflow');
          if (stackTypes[stackTypes.length - 1] === 'J' || stackTypes[stackTypes.length - 1] === 'D') {
            pop();
          } else {
            pop(); pop();
          }
          pcIndex++;
        } else if (opcode === 89) {
          var dup = popTyped();
          push(dup.value, dup.type); push(dup.value, dup.type); pcIndex++;
        } else if (opcode === 90) {
          var v1 = popTyped();
          var v2 = popTyped();
          push(v1.value, v1.type); push(v2.value, v2.type); push(v1.value, v1.type); pcIndex++;
        } else if (opcode === 91) {
          var a1 = popTyped();
          var a2 = popTyped();
          if (a2.type === 'J' || a2.type === 'D') {
            push(a1.value, a1.type); push(a2.value, a2.type); push(a1.value, a1.type);
          } else {
            var a3 = popTyped();
            push(a1.value, a1.type); push(a3.value, a3.type); push(a2.value, a2.type); push(a1.value, a1.type);
          }
          pcIndex++;
        } else if (opcode === 92) {
          var d1 = popTyped();
          if (d1.type === 'J' || d1.type === 'D') {
            push(d1.value, d1.type); push(d1.value, d1.type);
          } else {
            var d2 = popTyped();
            push(d2.value, d2.type); push(d1.value, d1.type); push(d2.value, d2.type); push(d1.value, d1.type);
          }
          pcIndex++;
        } else if (opcode === 93) {
          var e1 = popTyped();
          if (e1.type === 'J' || e1.type === 'D') {
            var e2 = popTyped();
            push(e1.value, e1.type); push(e2.value, e2.type); push(e1.value, e1.type);
          } else {
            var e3 = popTyped();
            var e4 = popTyped();
            push(e1.value, e1.type); push(e4.value, e4.type); push(e3.value, e3.type); push(e1.value, e1.type);
          }
          pcIndex++;
        } else if (opcode === 94) {
          var f1 = popTyped();
          if (f1.type === 'J' || f1.type === 'D') {
            var f2 = popTyped();
            var f3 = popTyped();
            push(f1.value, f1.type); push(f3.value, f3.type); push(f2.value, f2.type); push(f1.value, f1.type);
          } else {
            var f4 = popTyped();
            var f5 = popTyped();
            var f6 = popTyped();
            push(f1.value, f1.type); push(f4.value, f4.type); push(f6.value, f6.type);
            push(f5.value, f5.type); push(f4.value, f4.type); push(f1.value, f1.type);
          }
          pcIndex++;
        } else if (opcode === 95) {
          var s1 = popTyped();
          var s2 = popTyped();
          push(s1.value, s1.type); push(s2.value, s2.type); pcIndex++;
        } else if (opcode >= 96 && opcode <= 115) {
          var group = Math.floor((opcode - 96) / 4); // 0 add,1 sub,2 mul,3 div,4 rem
          var family = (opcode - 96) % 4; // 0 int,1 long,2 float,3 double
          if (family === 0) {
            var ib = popInt(); var ia = popInt(); var ir;
            if (group === 0) ir = (ia + ib) | 0;
            else if (group === 1) ir = (ia - ib) | 0;
            else if (group === 2) ir = Math.imul(ia, ib);
            else if (group === 3) { if (ib === 0) self.throwJava('java/lang/ArithmeticException', '/ by zero'); ir = (ia / ib) | 0; }
            else { if (ib === 0) self.throwJava('java/lang/ArithmeticException', '/ by zero'); ir = (ia % ib) | 0; }
            push(ir, 'I');
          } else if (family === 1) {
            var lb = popLong(); var la = popLong(); var lr;
            if (group === 0) lr = la + lb;
            else if (group === 1) lr = la - lb;
            else if (group === 2) lr = la * lb;
            else if (group === 3) { if (lb === 0n) self.throwJava('java/lang/ArithmeticException', '/ by zero'); lr = la / lb; }
            else { if (lb === 0n) self.throwJava('java/lang/ArithmeticException', '/ by zero'); lr = la % lb; }
            push(BigInt.asIntN(64, lr), 'J');
          } else if (family === 2) {
            var fb = popFloat(); var fa = popFloat(); var fr;
            if (group === 0) fr = fa + fb;
            else if (group === 1) fr = fa - fb;
            else if (group === 2) fr = fa * fb;
            else if (group === 3) fr = fa / fb;
            else fr = fa % fb;
            push(f32(fr), 'F');
          } else {
            var db = popDouble(); var da = popDouble(); var dr;
            if (group === 0) dr = da + db;
            else if (group === 1) dr = da - db;
            else if (group === 2) dr = da * db;
            else if (group === 3) dr = da / db;
            else dr = da % db;
            push(dr, 'D');
          }
          pcIndex++;
        } else if (opcode >= 116 && opcode <= 119) {
          var negType = ['I', 'J', 'F', 'D'][opcode - 116];
          if (negType === 'I') push((-popInt()) | 0, 'I');
          else if (negType === 'J') push(BigInt.asIntN(64, -popLong()), 'J');
          else if (negType === 'F') push(f32(-popFloat()), 'F');
          else push(-popDouble(), 'D');
          pcIndex++;
        } else if (opcode >= 120 && opcode <= 125) {
          var shiftKind = Math.floor((opcode - 120) / 2); // 0 shl,1 shr,2 ushr
          var shiftLong = (opcode - 120) % 2 === 1;
          var shift = popInt();
          if (shiftLong) {
            var lv = popLong();
            var lshift = BigInt(shift & 63);
            var lres;
            if (shiftKind === 0) lres = lv << lshift;
            else if (shiftKind === 1) lres = lv >> lshift;
            else lres = BigInt.asUintN(64, lv) >> lshift;
            push(BigInt.asIntN(64, lres), 'J');
          } else {
            var iv = popInt();
            var ires;
            if (shiftKind === 0) ires = iv << (shift & 31);
            else if (shiftKind === 1) ires = iv >> (shift & 31);
            else ires = iv >>> (shift & 31);
            push(ires | 0, 'I');
          }
          pcIndex++;
        } else if (opcode >= 126 && opcode <= 131) {
          var bitKind = Math.floor((opcode - 126) / 2); // 0 and,1 or,2 xor
          var bitLong = (opcode - 126) % 2 === 1;
          if (bitLong) {
            var b2l = popLong(); var b1l = popLong();
            var bl;
            if (bitKind === 0) bl = b1l & b2l;
            else if (bitKind === 1) bl = b1l | b2l;
            else bl = b1l ^ b2l;
            push(BigInt.asIntN(64, bl), 'J');
          } else {
            var b2i = popInt(); var b1i = popInt();
            var bi;
            if (bitKind === 0) bi = b1i & b2i;
            else if (bitKind === 1) bi = b1i | b2i;
            else bi = b1i ^ b2i;
            push(bi | 0, 'I');
          }
          pcIndex++;
        } else if (opcode === 132) {
          var incIndex = operands[0];
          var incDelta = (operands[1] << 24) >> 24;
          var oldValue = types.toInt(local(incIndex));
          setLocal(incIndex, (oldValue + incDelta) | 0);
          pcIndex++;
        } else if (opcode >= 133 && opcode <= 147) {
          var conversionValue = pop();
          if (opcode === 133) push(types.toLong(conversionValue), 'J');
          else if (opcode === 134) push(f32(types.toNumber(conversionValue)), 'F');
          else if (opcode === 135) push(types.toNumber(conversionValue), 'D');
          else if (opcode === 136) push(Number(BigInt.asIntN(32, types.toLong(conversionValue))) | 0, 'I');
          else if (opcode === 137) push(f32(Number(types.toLong(conversionValue))), 'F');
          else if (opcode === 138) push(Number(types.toLong(conversionValue)), 'D');
          else if (opcode === 139) push(doubleToInt(types.toNumber(conversionValue)), 'I');
          else if (opcode === 140) push(doubleToLong(types.toNumber(conversionValue)), 'J');
          else if (opcode === 141) push(types.toNumber(conversionValue), 'D');
          else if (opcode === 142) push(doubleToInt(types.toNumber(conversionValue)), 'I');
          else if (opcode === 143) push(doubleToLong(types.toNumber(conversionValue)), 'J');
          else if (opcode === 144) push(f32(types.toNumber(conversionValue)), 'F');
          else if (opcode === 145) push(((types.toInt(conversionValue) << 24) >> 24), 'I');
          else if (opcode === 146) push(types.toInt(conversionValue) & 0xffff, 'I');
          else push((types.toInt(conversionValue) << 16) >> 16, 'I');
          pcIndex++;
        } else if (opcode === 148) {
          var lcmpB = popLong(); var lcmpA = popLong();
          push(javaCompare(lcmpA, lcmpB), 'I'); pcIndex++;
        } else if (opcode === 149 || opcode === 150) {
          var fcmpB = popFloat(); var fcmpA = popFloat();
          if (Number.isNaN(fcmpA) || Number.isNaN(fcmpB)) push(opcode === 149 ? -1 : 1, 'I');
          else push(javaCompare(fcmpA, fcmpB), 'I');
          pcIndex++;
        } else if (opcode === 151 || opcode === 152) {
          var dcmpB = popDouble(); var dcmpA = popDouble();
          if (Number.isNaN(dcmpA) || Number.isNaN(dcmpB)) push(opcode === 151 ? -1 : 1, 'I');
          else push(javaCompare(dcmpA, dcmpB), 'I');
          pcIndex++;
        } else if (opcode >= 153 && opcode <= 158) {
          var ifValue = popInt();
          var take = opcode === 153 ? ifValue === 0 :
            opcode === 154 ? ifValue !== 0 :
            opcode === 155 ? ifValue < 0 :
            opcode === 156 ? ifValue >= 0 :
            opcode === 157 ? ifValue > 0 : ifValue <= 0;
          if (take) branch(instruction.target); else pcIndex++;
        } else if (opcode >= 159 && opcode <= 164) {
          var cmpB = popInt(); var cmpA = popInt();
          var cmpTake = opcode === 159 ? cmpA === cmpB :
            opcode === 160 ? cmpA !== cmpB :
            opcode === 161 ? cmpA < cmpB :
            opcode === 162 ? cmpA >= cmpB :
            opcode === 163 ? cmpA > cmpB : cmpA <= cmpB;
          if (cmpTake) branch(instruction.target); else pcIndex++;
        } else if (opcode === 165 || opcode === 166) {
          var refB = pop(); var refA = pop();
          var refTake = opcode === 165 ? refA === refB : refA !== refB;
          if (refTake) branch(instruction.target); else pcIndex++;
        } else if (opcode === 167) {
          branch(instruction.target);
        } else if (opcode === 168) {
          self.throwJava('java/lang/UnsupportedOperationException', 'jsr is not supported');
        } else if (opcode === 169) {
          self.throwJava('java/lang/UnsupportedOperationException', 'ret is not supported');
        } else if (opcode === 170 || opcode === 171) {
          var switchValue = popInt();
          var data = operands[0];
          var chosen = data.defaultTarget;
          if (opcode === 170) {
            if (switchValue >= data.low && switchValue <= data.high) {
              chosen = data.cases[switchValue - data.low].target;
            }
          } else {
            for (var sc = 0; sc < data.pairs.length; sc++) {
              if (data.pairs[sc].value === switchValue) { chosen = data.pairs[sc].target; break; }
            }
          }
          branch(chosen);
        } else if (opcode === 172) {
          return types.int32(pop());
        } else if (opcode === 173) {
          return types.toLong(pop());
        } else if (opcode === 174) {
          return f32(types.toNumber(pop()));
        } else if (opcode === 175) {
          return types.toNumber(pop());
        } else if (opcode === 176) {
          return pop();
        } else if (opcode === 177) {
          return undefined;
        } else if (opcode === 178) {
          var staticRef = resolveRef((operands[0] << 8) | operands[1]);
          var staticOwner = self.classInfo(staticRef.owner);
          self.initializeClass(staticOwner);
          var staticValue = self.getStaticField(staticOwner, staticRef.name, staticRef.descriptor);
          push(staticValue, types.stackType(staticRef.descriptor));
          pcIndex++;
        } else if (opcode === 179) {
          var putStaticRef = resolveRef((operands[0] << 8) | operands[1]);
          var putStaticOwner = self.classInfo(putStaticRef.owner);
          var putStaticValue = pop();
          self.initializeClass(putStaticOwner);
          self.putStaticField(putStaticOwner, putStaticRef.name, putStaticRef.descriptor, putStaticValue);
          pcIndex++;
        } else if (opcode === 180) {
          var fieldRef = resolveRef((operands[0] << 8) | operands[1]);
          var fieldOwner = self.classInfo(fieldRef.owner);
          var fieldObject = popRef();
          push(self.getInstanceField(fieldObject, fieldRef.name, fieldRef.descriptor, fieldOwner),
            types.stackType(fieldRef.descriptor));
          pcIndex++;
        } else if (opcode === 181) {
          var putFieldRef = resolveRef((operands[0] << 8) | operands[1]);
          var putFieldOwner = self.classInfo(putFieldRef.owner);
          var putFieldValue = pop();
          var putFieldObject = popRef();
          self.putInstanceField(putFieldObject, putFieldRef.name, putFieldRef.descriptor, putFieldValue, putFieldOwner);
          pcIndex++;
        } else if (opcode === 182 || opcode === 183 || opcode === 184 || opcode === 185) {
          var invokeRef = resolveRef((operands[0] << 8) | operands[1]);
          var invokeDescriptor = invokeArgs(invokeRef.descriptor);
          var invokeOwner = self.classInfo(invokeRef.owner);
          var invokeReceiver = (opcode === 184) ? null : popRef();
          if (opcode === 184) self.initializeClass(invokeOwner);
          var invokeResult;
          if (opcode === 182 || opcode === 185) {
            invokeResult = self.dispatchVirtual(invokeReceiver, invokeOwner, invokeRef.name, invokeRef.descriptor, invokeDescriptor.args);
          } else {
            invokeResult = self.invokeSpecial(invokeOwner, invokeRef.name, invokeRef.descriptor, invokeReceiver, invokeDescriptor.args);
          }
          if (invokeDescriptor.parsed.returnType !== 'V') {
            push(invokeResult, types.stackType(invokeDescriptor.parsed.returnType));
          }
          pcIndex++;
        } else if (opcode === 186) {
          var dynamicIndex = (operands[0] << 8) | operands[1];
          var dynamicEntry = classFile.constantPool[dynamicIndex];
          var dynamicDesc = runtime.constantNameAndType(classFile, dynamicEntry.second).descriptor;
          var dynamicParsed = types.parseMethodDescriptor(dynamicDesc);
          var dynamicArgs = new Array(dynamicParsed.params.length);
          for (var dai = dynamicParsed.params.length - 1; dai >= 0; dai--) dynamicArgs[dai] = pop();
          var dynamicResult = self.invokeDynamic(classFile, dynamicIndex, dynamicArgs);
          if (dynamicParsed.returnType !== 'V') push(dynamicResult, types.stackType(dynamicParsed.returnType));
          pcIndex++;
        } else if (opcode === 187) {
          var newName = runtime.constantClassName(classFile, (operands[0] << 8) | operands[1]);
          var newInfo = self.classInfo(newName);
          self.initializeClass(newInfo);
          push(self.allocateObject(newInfo), 'L');
          pcIndex++;
        } else if (opcode === 188) {
          var arrayLength = popInt();
          var atype = operands[0];
          var primitive = atype === 4 ? 'Z' : atype === 5 ? 'C' : atype === 6 ? 'F' :
            atype === 7 ? 'D' : atype === 8 ? 'B' : atype === 9 ? 'S' :
            atype === 10 ? 'I' : 'J';
          push(self.newArray('[' + primitive, arrayLength), 'L');
          pcIndex++;
        } else if (opcode === 189) {
          var componentName = runtime.constantClassName(classFile, (operands[0] << 8) | operands[1]);
          var componentDescriptor = 'L' + componentName + ';';
          var anewLength = popInt();
          push(self.newArray('[' + componentDescriptor, anewLength), 'L');
          pcIndex++;
        } else if (opcode === 190) {
          push(arrayOf(pop()).data.length, 'I'); pcIndex++;
        } else if (opcode === 191) {
          self.throwValue(pop());
        } else if (opcode === 192) {
          var castName = runtime.constantClassName(classFile, (operands[0] << 8) | operands[1]);
          var castValue = pop();
          if (castValue !== null && castValue !== undefined && !self.isInstance(castValue, castName)) {
            self.throwJava('java/lang/ClassCastException', self.objectClassName(castValue) + ' -> ' + castName);
          }
          push(castValue, 'L');
          pcIndex++;
        } else if (opcode === 193) {
          var instanceName = runtime.constantClassName(classFile, (operands[0] << 8) | operands[1]);
          var instanceValue = pop();
          push(self.isInstance(instanceValue, instanceName) ? 1 : 0, 'I');
          pcIndex++;
        } else if (opcode === 194 || opcode === 195) {
          popRef(); // single-threaded runtime: monitors are no-ops
          pcIndex++;
        } else if (opcode === 196) {
          var wideOpcode = instruction.modifiedOpcode;
          if (wideOpcode >= 21 && wideOpcode <= 25) {
            push(local(operands[0]), ['I', 'J', 'F', 'D', 'L'][wideOpcode - 21]);
            pcIndex++;
          } else if (wideOpcode >= 54 && wideOpcode <= 58) {
            setLocal(operands[0], pop());
            pcIndex++;
          } else if (wideOpcode === 132) {
            setLocal(operands[0], (types.toInt(local(operands[0])) + operands[1]) | 0);
            pcIndex++;
          } else {
            self.throwJava('java/lang/UnsupportedOperationException', 'wide ret is not supported');
          }
        } else if (opcode === 197) {
          var multiName = runtime.constantClassName(classFile, (operands[0] << 8) | operands[1]);
          var dims = operands[2];
          var dimensionValues = new Array(dims);
          for (var dv = dims - 1; dv >= 0; dv--) dimensionValues[dv] = popInt();
          push(self.multiArray(multiName, dimensionValues, 0), 'L');
          pcIndex++;
        } else if (opcode === 198 || opcode === 199) {
          var nullValue = pop();
          var nullTake = opcode === 198 ? (nullValue === null || nullValue === undefined) :
            (nullValue !== null && nullValue !== undefined);
          if (nullTake) branch(instruction.target); else pcIndex++;
        } else if (opcode === 200) {
          branch(instruction.target);
        } else if (opcode === 201) {
          self.throwJava('java/lang/UnsupportedOperationException', 'jsr_w is not supported');
        } else {
          self.throwJava('java/lang/UnsupportedOperationException',
            'Opcode ' + instruction.name + ' is not supported');
        }
      } catch (error) {
        if (error instanceof JavaThrowable) {
          var handlerPc = self.findExceptionHandler(classFile, code, startPc, error.javaException);
          if (handlerPc !== -1) {
            stack.length = 0;
            stackTypes.length = 0;
            stack.push(error.javaException);
            stackTypes.push('L');
            pcIndex = offsets[handlerPc];
            continue;
          }
        }
        throw error;
      }
    }
  };

  runtime.JavaRuntime.prototype.dispatchVirtual = function (receiver, refOwner, name, descriptor, args) {
    if (receiver === null || receiver === undefined) {
      this.throwJava('java/lang/NullPointerException', name);
    }
    var actual = this.objectClassInfo(receiver);
    var resolved = this.findMethod(actual, name, descriptor);
    if (resolved && resolved.method.code) {
      return this.execute(resolved.owner, resolved.method, receiver, args);
    }
    if (resolved && (resolved.method.access & ABSTRACT) !== 0) {
      return this.invokeHostByName(actual, name, descriptor, receiver, args);
    }
    if (resolved) {
      return this.execute(resolved.owner, resolved.method, receiver, args);
    }
    return this.invokeHostByName(actual, name, descriptor, receiver, args);
  };

  runtime.JavaRuntime.prototype.invokeSpecial = function (ownerInfo, name, descriptor, receiver, args) {
    var resolved = this.findMethod(ownerInfo, name, descriptor);
    if (resolved) {
      if (resolved.method.name === '<init>') this.initializeClass(ownerInfo);
      return this.execute(resolved.owner, resolved.method, receiver, args);
    }
    return this.invokeHostByName(ownerInfo, name, descriptor, receiver, args);
  };

  runtime.JavaRuntime.prototype.invokeHostByName = function (startInfo, name, descriptor, receiver, args) {
    var self = this;
    var fn = null;
    this.walkHierarchy(startInfo, function (info) {
      var candidate = self.hostMethods[info.name + '#' + name + descriptor];
      if (candidate) {
        fn = candidate;
        return false;
      }
    });
    if (!fn) {
      this.throwJava('java/lang/NoSuchMethodError', startInfo.name + '.' + name + descriptor);
    }
    return fn.call(this, receiver, args || []);
  };

  runtime.JavaRuntime.prototype.invokeDynamic = function (classFile, index, args) {
    var entry = classFile.constantPool[index];
    if (!entry || entry.tag !== 18) throw new Error('Invalid invokedynamic constant ' + index);
    var nat = runtime.constantNameAndType(classFile, entry.second);
    var descriptor = types.parseMethodDescriptor(nat.descriptor);
    args = args || [];
    var bootstrap = classFile.bootstrapMethods && classFile.bootstrapMethods[entry.first];
    if (!bootstrap) {
      this.throwJava('java/lang/UnsupportedOperationException', 'Missing bootstrap method for ' + nat.name);
    }
    var handle = runtime.resolveConstant(classFile, bootstrap.methodRef);
    var reference = handle && handle.reference;

    // Java lambdas and method references are emitted as invokedynamic calls
    // backed by LambdaMetafactory. Represent each closure as a tiny host class
    // implementing the target functional interface. The captured values stay
    // on that object, while the actual lambda body remains ordinary mod
    // bytecode and is executed by this interpreter.
    if (reference && reference.owner === 'java/lang/invoke/LambdaMetafactory') {
      if (reference.name !== 'metafactory' && reference.name !== 'altMetafactory') {
        this.throwJava('java/lang/UnsupportedOperationException',
          'Unsupported LambdaMetafactory method: ' + reference.name);
      }
      if (!bootstrap.arguments || bootstrap.arguments.length < 3) {
        this.throwJava('java/lang/BootstrapMethodError', 'Incomplete LambdaMetafactory arguments');
      }

      var samType = runtime.resolveConstant(classFile, bootstrap.arguments[0]);
      var implementation = runtime.resolveConstant(classFile, bootstrap.arguments[1]);
      var instantiatedType = runtime.resolveConstant(classFile, bootstrap.arguments[2]);
      if (!samType || samType.kind !== 'methodType' ||
          !implementation || implementation.kind !== 'methodHandle' ||
          !implementation.reference || !instantiatedType || instantiatedType.kind !== 'methodType') {
        this.throwJava('java/lang/BootstrapMethodError', 'Invalid LambdaMetafactory argument types');
      }

      var implRef = implementation.reference;
      var implKind = implementation.referenceKind;
      var targetType = descriptor.returnType;
      if (!targetType || targetType.charAt(0) !== 'L' || targetType.charAt(targetType.length - 1) !== ';') {
        this.throwJava('java/lang/BootstrapMethodError', 'Lambda target is not an interface reference');
      }
      var targetInterface = targetType.slice(1, -1);
      var lambdaId = (this.lambdaSequence = (this.lambdaSequence || 0) + 1);
      var lambdaClass = 'net/updraft/runtime/Lambda
      var joined = '';
      for (var i = 0; i < args.length; i++) joined += this.formatForType(args[i], descriptor.params[i]);
      return joined;
    }
    if (reference.name !== 'makeConcatWithConstants') {
      this.throwJava('java/lang/UnsupportedOperationException',
        'Unsupported StringConcatFactory method: ' + reference.name);
    }
    var recipeValue = runtime.resolveConstant(classFile, bootstrap.arguments[0]);
    var recipe = recipeValue && recipeValue.kind === 'string' ? recipeValue.value : String(recipeValue);
    var constants = [];
    for (var c = 1; c < bootstrap.arguments.length; c++) {
      constants.push(runtime.resolveConstant(classFile, bootstrap.arguments[c]));
    }
    var out = '';
    var argIndex = 0;
    var constantIndex = 0;
    for (var r = 0; r < recipe.length; r++) {
      var ch = recipe.charAt(r);
      if (ch === '\u0001') {
        if (argIndex >= args.length) {
          this.throwJava('java/lang/IllegalArgumentException', 'StringConcatFactory recipe argument mismatch');
        }
        out += this.formatForType(args[argIndex], descriptor.params[argIndex]);
        argIndex++;
      } else if (ch === '\u0002') {
        if (constantIndex >= constants.length) {
          this.throwJava('java/lang/IllegalArgumentException', 'StringConcatFactory recipe constant mismatch');
        }
        var constant = constants[constantIndex++];
        if (constant && typeof constant === 'object' && constant.kind === 'string') constant = constant.value;
        out += this.toJavaString(constant);
      } else {
        out += ch;
      }
    }
    return out;
  };

  runtime.JavaRuntime.prototype.invokeStaticByName = function (className, name, descriptor, args) {
    var info = this.classInfo(className);
    this.initializeClass(info);
    var resolved = this.findMethod(info, name, descriptor);
    if (!resolved) {
      return this.invokeHostByName(info, name, descriptor, null, args || []);
    }
    return this.execute(resolved.owner, resolved.method, null, args || []);
  };

  /** Invokes an instance method by name using virtual dispatch. */
  runtime.JavaRuntime.prototype.invokeVirtualByName = function (receiver, name, descriptor, args) {
    if (receiver === null || receiver === undefined) {
      this.throwJava('java/lang/NullPointerException', name);
    }
    var info = this.objectClassInfo(receiver);
    var resolved = this.findMethod(info, name, descriptor);
    if (!resolved) {
      return this.invokeHostByName(info, name, descriptor, receiver, args || []);
    }
    return this.execute(resolved.owner, resolved.method, receiver, args || []);
  };

  runtime.JavaRuntime.prototype.construct = function (className, descriptor, args) {
    var info = this.classInfo(className);
    this.initializeClass(info);
    var object = this.allocateObject(info);
    var init = this.findMethod(info, '<init>', descriptor);
    if (init) this.execute(init.owner, init.method, object, args || []);
    else this.invokeHostByName(info, '<init>', descriptor, object, args || []);
    return object;
  };

  runtime.JavaRuntime.prototype.getStaticByName = function (className, name, descriptor) {
    var info = this.classInfo(className);
    this.initializeClass(info);
    return this.getStaticField(info, name, descriptor);
  };

  runtime.JavaRuntime.prototype.putStaticByName = function (className, name, descriptor, value) {
    var info = this.classInfo(className);
    this.initializeClass(info);
    this.putStaticField(info, name, descriptor, value);
  };
})();
 + lambdaId;
      var interfaces = [targetInterface];
      var bridgeTypes = [];

      if (reference.name === 'altMetafactory') {
        var flagsValue = runtime.resolveConstant(classFile, bootstrap.arguments[3]);
        var flags = Number(flagsValue) | 0;
        var argumentIndex = 4;
        if (flags & 1) interfaces.push('java/io/Serializable');
        if (flags & 2) {
          var markerCount = Number(runtime.resolveConstant(classFile, bootstrap.arguments[argumentIndex++])) | 0;
          for (var markerIndex = 0; markerIndex < markerCount; markerIndex++) {
            var marker = runtime.resolveConstant(classFile, bootstrap.arguments[argumentIndex++]);
            if (!marker || marker.kind !== 'class') {
              this.throwJava('java/lang/BootstrapMethodError', 'Invalid lambda marker interface');
            }
            interfaces.push(marker.name);
          }
        }
        if (flags & 4) {
          var bridgeCount = Number(runtime.resolveConstant(classFile, bootstrap.arguments[argumentIndex++])) | 0;
          for (var bridgeIndex = 0; bridgeIndex < bridgeCount; bridgeIndex++) {
            var bridge = runtime.resolveConstant(classFile, bootstrap.arguments[argumentIndex++]);
            if (!bridge || bridge.kind !== 'methodType') {
              this.throwJava('java/lang/BootstrapMethodError', 'Invalid lambda bridge method type');
            }
            bridgeTypes.push(bridge.descriptor);
          }
        }
      }

      var captured = args.slice();
      var self = this;
      this.registerHostClass(lambdaClass, 'java/lang/Object', function (runtimeInstance) {
        return {
          __javaObject: runtimeInstance.ensureHostClass(lambdaClass),
          __hostClass: lambdaClass,
          __lambdaCaptured: captured.slice()
        };
      });
      this.registerHostInterfaces(lambdaClass, interfaces);

      function invokeLambda(receiver, samArgs) {
        var callArgs = receiver.__lambdaCaptured.slice();
        if (implKind === 6) {
          return self.invokeStaticByName(implRef.owner, implRef.name, implRef.descriptor,
            callArgs.concat(samArgs));
        }
        if (implKind === 8) {
          return self.construct(implRef.owner, implRef.descriptor, callArgs.concat(samArgs));
        }
        if (implKind === 5 || implKind === 7 || implKind === 9) {
          var target;
          if (callArgs.length) {
            target = callArgs.shift();
          } else {
            if (!samArgs.length) {
              self.throwJava('java/lang/BootstrapMethodError', 'Unbound lambda receiver is missing');
            }
            target = samArgs.shift();
          }
          if (target === null || target === undefined) {
            self.throwJava('java/lang/NullPointerException', implRef.name);
          }
          var methodArgs = callArgs.concat(samArgs);
          if (implKind === 7) {
            return self.invokeSpecial(self.classInfo(implRef.owner), implRef.name,
              implRef.descriptor, target, methodArgs);
          }
          return self.invokeVirtualByName(target, implRef.name, implRef.descriptor, methodArgs);
        }
        self.throwJava('java/lang/UnsupportedOperationException',
          'Unsupported lambda method handle kind: ' + implKind);
      }

      var samDescriptor = samType.descriptor;
      this.registerHostMethod(lambdaClass, nat.name, samDescriptor, invokeLambda);
      for (var bridgeIndex2 = 0; bridgeIndex2 < bridgeTypes.length; bridgeIndex2++) {
        this.registerHostMethod(lambdaClass, nat.name, bridgeTypes[bridgeIndex2], invokeLambda);
      }
      return {
        __javaObject: this.ensureHostClass(lambdaClass),
        __hostClass: lambdaClass,
        __lambdaCaptured: captured
      };
    }

    if (!reference || reference.owner !== 'java/lang/invoke/StringConcatFactory') {
      this.throwJava('java/lang/UnsupportedOperationException',
        'Unsupported invokedynamic bootstrap: ' + (reference ? reference.owner + '.' + reference.name : 'unknown'));
    }
    if (reference.name === 'makeConcat') {
      var joined = '';
      for (var i = 0; i < args.length; i++) joined += this.formatForType(args[i], descriptor.params[i]);
      return joined;
    }
    if (reference.name !== 'makeConcatWithConstants') {
      this.throwJava('java/lang/UnsupportedOperationException',
        'Unsupported StringConcatFactory method: ' + reference.name);
    }
    var recipeValue = runtime.resolveConstant(classFile, bootstrap.arguments[0]);
    var recipe = recipeValue && recipeValue.kind === 'string' ? recipeValue.value : String(recipeValue);
    var constants = [];
    for (var c = 1; c < bootstrap.arguments.length; c++) {
      constants.push(runtime.resolveConstant(classFile, bootstrap.arguments[c]));
    }
    var out = '';
    var argIndex = 0;
    var constantIndex = 0;
    for (var r = 0; r < recipe.length; r++) {
      var ch = recipe.charAt(r);
      if (ch === '\u0001') {
        if (argIndex >= args.length) {
          this.throwJava('java/lang/IllegalArgumentException', 'StringConcatFactory recipe argument mismatch');
        }
        out += this.formatForType(args[argIndex], descriptor.params[argIndex]);
        argIndex++;
      } else if (ch === '\u0002') {
        if (constantIndex >= constants.length) {
          this.throwJava('java/lang/IllegalArgumentException', 'StringConcatFactory recipe constant mismatch');
        }
        var constant = constants[constantIndex++];
        if (constant && typeof constant === 'object' && constant.kind === 'string') constant = constant.value;
        out += this.toJavaString(constant);
      } else {
        out += ch;
      }
    }
    return out;
  };

  runtime.JavaRuntime.prototype.invokeStaticByName = function (className, name, descriptor, args) {
    var info = this.classInfo(className);
    this.initializeClass(info);
    var resolved = this.findMethod(info, name, descriptor);
    if (!resolved) {
      return this.invokeHostByName(info, name, descriptor, null, args || []);
    }
    return this.execute(resolved.owner, resolved.method, null, args || []);
  };

  /** Invokes an instance method by name using virtual dispatch. */
  runtime.JavaRuntime.prototype.invokeVirtualByName = function (receiver, name, descriptor, args) {
    if (receiver === null || receiver === undefined) {
      this.throwJava('java/lang/NullPointerException', name);
    }
    var info = this.objectClassInfo(receiver);
    var resolved = this.findMethod(info, name, descriptor);
    if (!resolved) {
      return this.invokeHostByName(info, name, descriptor, receiver, args || []);
    }
    return this.execute(resolved.owner, resolved.method, receiver, args || []);
  };

  runtime.JavaRuntime.prototype.construct = function (className, descriptor, args) {
    var info = this.classInfo(className);
    this.initializeClass(info);
    var object = this.allocateObject(info);
    var init = this.findMethod(info, '<init>', descriptor);
    if (init) this.execute(init.owner, init.method, object, args || []);
    else this.invokeHostByName(info, '<init>', descriptor, object, args || []);
    return object;
  };

  runtime.JavaRuntime.prototype.getStaticByName = function (className, name, descriptor) {
    var info = this.classInfo(className);
    this.initializeClass(info);
    return this.getStaticField(info, name, descriptor);
  };

  runtime.JavaRuntime.prototype.putStaticByName = function (className, name, descriptor, value) {
    var info = this.classInfo(className);
    this.initializeClass(info);
    this.putStaticField(info, name, descriptor, value);
  };
})();
