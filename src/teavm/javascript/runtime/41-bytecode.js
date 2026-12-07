(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;

  var NAMES = ('nop aconst_null iconst_m1 iconst_0 iconst_1 iconst_2 iconst_3 iconst_4 iconst_5 ' +
    'lconst_0 lconst_1 fconst_0 fconst_1 fconst_2 dconst_0 dconst_1 bipush sipush ldc ldc_w ldc2_w ' +
    'iload lload fload dload aload iload_0 iload_1 iload_2 iload_3 lload_0 lload_1 lload_2 lload_3 ' +
    'fload_0 fload_1 fload_2 fload_3 dload_0 dload_1 dload_2 dload_3 aload_0 aload_1 aload_2 aload_3 ' +
    'iaload laload faload daload aaload baload caload saload istore lstore fstore dstore astore ' +
    'istore_0 istore_1 istore_2 istore_3 lstore_0 lstore_1 lstore_2 lstore_3 fstore_0 fstore_1 ' +
    'fstore_2 fstore_3 dstore_0 dstore_1 dstore_2 dstore_3 astore_0 astore_1 astore_2 astore_3 ' +
    'iastore lastore fastore dastore aastore bastore castore sastore pop pop2 dup dup_x1 dup_x2 ' +
    'dup2 dup2_x1 dup2_x2 swap iadd ladd fadd dadd isub lsub fsub dsub imul lmul fmul dmul idiv ' +
    'ldiv fdiv ddiv irem lrem frem drem ineg lneg fneg dneg ishl lshl ishr lshr iushr lushr iand ' +
    'land ior lor ixor lxor iinc i2l i2f i2d l2i l2f l2d f2i f2l f2d d2i d2l d2f i2b i2c i2s ' +
    'lcmp fcmpl fcmpg dcmpl dcmpg ifeq ifne iflt ifge ifgt ifle if_icmpeq if_icmpne if_icmplt ' +
    'if_icmpge if_icmpgt if_icmple if_acmpeq if_acmpne goto jsr ret tableswitch lookupswitch ' +
    'ireturn lreturn freturn dreturn areturn return getstatic putstatic getfield putfield ' +
    'invokevirtual invokespecial invokestatic invokeinterface invokedynamic new newarray anewarray ' +
    'arraylength athrow checkcast instanceof monitorenter monitorexit wide multianewarray ifnull ' +
    'ifnonnull goto_w jsr_w').split(' ');

  function operandSize(opcode) {
    if (opcode === 16 || opcode === 18 ||
        (opcode >= 21 && opcode <= 25) ||
        (opcode >= 54 && opcode <= 58) ||
        opcode === 169 || opcode === 188) return 1;
    if (opcode === 17 || opcode === 19 || opcode === 20 || opcode === 132 ||
        (opcode >= 153 && opcode <= 168) ||
        (opcode >= 178 && opcode <= 184) ||
        opcode === 187 || opcode === 189 || opcode === 192 || opcode === 193 ||
        opcode === 198 || opcode === 199) return 2;
    if (opcode === 185 || opcode === 186 || opcode === 200 || opcode === 201) return 4;
    if (opcode === 197) return 3;
    return 0;
  }

  function isBranch(opcode) {
    return (opcode >= 153 && opcode <= 168) || opcode === 198 || opcode === 199 ||
      opcode === 200 || opcode === 201;
  }

  /**
   * Decodes a method's Code array into instructions. When validateBranches is
   * true (the default) every relative branch, switch target and exception
   * handler must land on a real instruction boundary inside the method.
   */
  runtime.decodeBytecode = function (input, options) {
    if (!Array.isArray(input) && !ArrayBuffer.isView(input)) {
      throw new TypeError('Expected method Code bytes');
    }
    var bytes = input instanceof Uint8Array ? input : new Uint8Array(input);
    var view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
    var validateBranches = !options || options.validateBranches !== false;
    var result = [];
    var pc = 0;

    function u1(pos) {
      if (pos >= bytes.length) throw new Error('Truncated bytecode at ' + pos);
      return bytes[pos];
    }
    function u2(pos) {
      if (pos + 2 > bytes.length) throw new Error('Truncated bytecode at ' + pos);
      return view.getUint16(pos, false);
    }
    function s2(pos) {
      if (pos + 2 > bytes.length) throw new Error('Truncated bytecode at ' + pos);
      return view.getInt16(pos, false);
    }
    function s4(pos) {
      if (pos + 4 > bytes.length) throw new Error('Truncated bytecode at ' + pos);
      return view.getInt32(pos, false);
    }

    while (pc < bytes.length) {
      var start = pc;
      var opcode = u1(pc++);
      var name = NAMES[opcode];
      if (!name) throw new Error('Unknown or reserved JVM opcode ' + opcode + ' at ' + start);
      var operands = [];
      var target = null;
      var switchTargets = null;

      if (opcode === 170 || opcode === 171) {
        while ((pc & 3) !== 0) ++pc;
        if (pc + 12 > bytes.length) throw new Error('Truncated switch at ' + start);
        var defaultOffset = s4(pc);
        pc += 4;
        if (opcode === 170) {
          var low = s4(pc);
          pc += 4;
          var high = s4(pc);
          pc += 4;
          if (high < low) throw new Error('Invalid tableswitch range at ' + start);
          var count = high - low + 1;
          if (count > 65536) throw new Error('tableswitch is too large at ' + start);
          if (pc + count * 4 > bytes.length) throw new Error('Truncated tableswitch at ' + start);
          var cases = [];
          switchTargets = [start + defaultOffset];
          for (var t = 0; t < count; ++t) {
            var caseTarget = start + s4(pc);
            pc += 4;
            cases.push({ value: low + t, target: caseTarget });
            switchTargets.push(caseTarget);
          }
          operands = [{ defaultTarget: start + defaultOffset, low: low, high: high, cases: cases }];
        } else {
          var pairCount = s4(pc);
          pc += 4;
          if (pairCount < 0 || pairCount > 65536) throw new Error('Invalid lookupswitch pair count at ' + start);
          if (pc + pairCount * 8 > bytes.length) throw new Error('Truncated lookupswitch at ' + start);
          var pairs = [];
          switchTargets = [start + defaultOffset];
          var previous = null;
          for (var q = 0; q < pairCount; ++q) {
            var matchValue = s4(pc);
            pc += 4;
            if (previous !== null && matchValue <= previous) {
              throw new Error('Unsorted lookupswitch pairs at ' + start);
            }
            previous = matchValue;
            var pairTarget = start + s4(pc);
            pc += 4;
            pairs.push({ value: matchValue, target: pairTarget });
            switchTargets.push(pairTarget);
          }
          operands = [{ defaultTarget: start + defaultOffset, pairs: pairs }];
        }
      } else if (opcode === 196) {
        var modified = u1(pc++);
        var modifiedName = NAMES[modified];
        if (modified !== 21 && modified !== 22 && modified !== 23 && modified !== 24 && modified !== 25 &&
            modified !== 54 && modified !== 55 && modified !== 56 && modified !== 57 && modified !== 58 &&
            modified !== 169 && modified !== 132) {
          throw new Error('Invalid wide opcode ' + modified);
        }
        var wideIndex = u2(pc);
        pc += 2;
        operands = [wideIndex];
        if (modified === 132) {
          operands.push(s2(pc));
          pc += 2;
        }
        name = 'wide ' + modifiedName;
        result.push({
          offset: start,
          opcode: opcode,
          modifiedOpcode: modified,
          name: name,
          operands: operands,
          target: null,
          switchTargets: null,
          length: pc - start
        });
        continue;
      } else {
        var size = operandSize(opcode);
        if (pc + size > bytes.length) {
          throw new Error('Truncated operands for ' + name + ' at ' + start);
        }
        for (var b = 0; b < size; ++b) operands.push(u1(pc++));
        if (isBranch(opcode)) {
          target = start + (size === 4 ? s4(start + 1) : s2(start + 1));
        }
        if (opcode === 188) {
          if (operands[0] < 4 || operands[0] > 11) throw new Error('Invalid newarray type at ' + start);
        } else if (opcode === 197) {
          if (operands[2] < 1) throw new Error('Invalid multianewarray dimensions at ' + start);
        } else if (opcode === 185) {
          if (operands[2] === 0) throw new Error('Invalid invokeinterface count at ' + start);
        } else if (opcode === 186) {
          if (operands[2] !== 0 || operands[3] !== 0) throw new Error('Invalid invokedynamic padding at ' + start);
        }
      }

      if (pc > bytes.length) throw new Error('Instruction extends beyond method bytecode at ' + start);
      result.push({
        offset: start,
        opcode: opcode,
        name: name,
        operands: operands,
        target: target,
        switchTargets: switchTargets,
        length: pc - start
      });
    }

    if (validateBranches && result.length > 0) {
      var boundaries = Object.create(null);
      for (var r = 0; r < result.length; ++r) boundaries[result[r].offset] = true;
      function check(value, origin) {
        if (!Number.isInteger(value) || value < 0 || value >= bytes.length || !boundaries[value]) {
          throw new Error('Branch target ' + value + ' from offset ' + origin +
            ' is not an instruction boundary');
        }
      }
      for (var s = 0; s < result.length; ++s) {
        var instruction = result[s];
        if (instruction.target !== null) check(instruction.target, instruction.offset);
        if (instruction.switchTargets) {
          for (var st = 0; st < instruction.switchTargets.length; ++st) {
            check(instruction.switchTargets[st], instruction.offset);
          }
        }
      }
    }
    return result;
  };

  /**
   * Validates exception-table ranges against decoded instruction boundaries.
   * The end pc may equal code.length, matching the JVM's exclusive range.
   */
  runtime.validateExceptionTable = function (code, instructions) {
    if (!code || !code.exceptions) return;
    var boundaries = Object.create(null);
    boundaries[code.bytes.length] = true;
    for (var i = 0; i < instructions.length; ++i) boundaries[instructions[i].offset] = true;
    for (var e = 0; e < code.exceptions.length; ++e) {
      var handler = code.exceptions[e];
      if (!boundaries[handler.start]) {
        throw new Error('Exception range start ' + handler.start + ' is not an instruction boundary');
      }
      if (!boundaries[handler.end]) {
        throw new Error('Exception range end ' + handler.end + ' is not an instruction boundary');
      }
      if (!boundaries[handler.handler]) {
        throw new Error('Exception handler ' + handler.handler + ' is not an instruction boundary');
      }
    }
  };

  runtime.bytecodeOpcodeNames = function () { return NAMES.slice(); };
})();
