#!/usr/bin/env python3
"""26.3 -> 26.4: the mechanical part of the code port (run once from the worktree's root)."""
import re, subprocess

FILES = subprocess.check_output(['git', 'ls-files', '*.java'], text=True).split()


def body_end(s, i):
    depth = 0
    while True:
        if s[i] == '{': depth += 1
        elif s[i] == '}':
            depth -= 1
            if depth == 0: return i
        i += 1


def gui(s):
    """extractX(graphics, mouseX, mouseY, partialTicks) lost everything but the graphics, which know the mouse"""
    pat = re.compile(r'\b(void (extractRenderState|extractBackground|extractContents|extractLabels|extractWidgetRenderState)\(GuiGraphicsExtractor (\w+)), int (\w+), int (\w+)(?:, float (\w+))?\) \{')
    pos = 0
    while True:
        m = pat.search(s, pos)
        if not m: return s
        head, name, g, x, y, t = m.groups()
        end = body_end(s, m.end() - 1)
        body = s[m.end():end]
        body = re.sub(r'(super|this\.\w+)\.(extractRenderState|extractBackground|extractContents|extractLabels)\(%s, %s, %s(?:, \w+)?\)' % (g, x, y), r'\1.\2(%s)' % g, body)
        indent = re.match(r'\n(\s*)', body)
        indent = indent.group(1) if indent and body.strip() else ''
        decl = ''
        for var, call, kind in ((x, 'mouseX', 'int'), (y, 'mouseY', 'int'), (t, 'partialTicks', 'float')):
            if var and re.search(r'\b%s\b' % var, body): decl += '\n%s%s %s = %s.%s();' % (indent, kind, var, g, call)
        new = head + ') {' + decl + body
        s = s[:m.start()] + new + s[end:]
        pos = m.start() + len(head)


def slots(path, s):
    """Slot needs its section (keyboard groups of the container screens)"""
    out, i = '', 0
    for m in re.finditer(r'new Slot\((\w+(?:\.\w+)*), ', s):
        depth, j = 1, m.end()
        while depth:
            depth += {'(': 1, ')': -1}.get(s[j], 0)
            j += 1
        args = s[m.end():j - 1]
        inv = m.group(1)
        if 'layerInventory' in inv or inv == 'inventory':
            section = 'INVENTORY' if '9 + 9' in args else 'HOTBAR'
        else:
            section = 'CONTAINER'
        out += s[i:j - 1] + ', Slot.Section.%s)' % section
        i = j
    return out + s[i:]


for f in FILES:
    o = s = open(f).read()
    if 'Mth.clamp(' in s:
        s = s.replace('Mth.clamp(', 'Clamp.clamp(')
        s = re.sub(r'\nimport ', '\nimport com.github.alexthe666.rats.server.misc.Clamp;\nimport ', s, count=1)
    s = gui(s)
    if 'new Slot(' in s: s = slots(f, s)
    s = s.replace('SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F)', 'SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK)')
    s = re.sub(r'(\w+(?:\.\w+)*)\.getTextureDiffuseColor\(\)', r'net.minecraft.util.CommonColors.TEXTURE_TINT_COLORS.pick(\1)', s)
    s = re.sub(r'(DyeColor\.(?:WHITE|byId\(\w+\)))\.getFireworkColor\(\)', r'net.minecraft.world.item.component.FireworkExplosion.DEFAULT_COLOR_TINTS.pick(\1)', s)
    if s != o: open(f, 'w').write(s)
