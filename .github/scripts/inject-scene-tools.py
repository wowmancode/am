"""Connect the helpers at the native shape, render, recent-effect and decoration call sites."""
from pathlib import Path
import sys

base = Path(sys.argv[1]) / 'smali'
motion = 'com/alightcreative/app/motion/'
scene = 'L' + motion + 'scene/'
element = scene + 'SceneElement;'
helper = 'Lcom/wowmancode/customfx/SceneDepth;->'


def hook(cls, anchor, replacement):
    path = base / (cls + '.smali')
    text = path.read_text()
    if replacement in text:
        return
    if text.count(anchor) != 1:
        raise SystemExit(f'Unexpected {cls} hook: {anchor}')
    path.write_text(text.replace(anchor, replacement))


# Only expand the actual draw loop, leaving preflight, audio and overlays alone.
draw = f'''    :goto_18
    invoke-virtual/range {{p0 .. p0}}, {scene}Scene;->getElements()Ljava/util/List;

    move-result-object v1'''
hook(motion+'scene/SceneKt', draw, draw + f'''
    move/from16 v2, v38
    move-object/from16 v3, p11
    invoke-static {{v1, v2, v3}}, {helper}order(Ljava/util/List;ILjava/lang/Long;)Ljava/util/List;
    move-result-object v1''')

shape = '    invoke-interface {v0, v5}, Ljava/util/Collection;->add(Ljava/lang/Object;)Z\n\n    goto :goto_1'
hook(motion+'activities/EditActivity', shape,
     f'    invoke-static {{v0, v5}}, {helper}shape(Ljava/util/List;Lh1/f0;)V\n' + shape)
icon = '    invoke-virtual {v2, v7}, Landroid/widget/ImageView;->setImageBitmap(Landroid/graphics/Bitmap;)V'
hook('h1/f', icon, icon + f'''
    iget-object v3, v0, Lh1/f;->c:Ljava/util/List;
    invoke-static {{v2, v3, v1}}, {helper}icon(Landroid/widget/ImageView;Ljava/util/List;I)V''')
add = f'    invoke-interface {{v3, v1}}, {scene}SceneHolder;->add({element}){element}'
hook(motion+'activities/EditActivity$k', add, f'''    move-object/from16 v2, p2
    invoke-static {{v1, v2}}, {helper}create({element}Lh1/f0;){element}
    move-result-object v1
''' + add)

title = '    invoke-virtual {v2, v3}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V\n\n    if-eqz v4, :cond_4'
hook('k1/d$c$a', title, f'''    invoke-virtual {{v1}}, {scene}visualeffect/VisualEffect;->getId()Ljava/lang/String;
    move-result-object v8
    invoke-static {{v2, v3, v8}}, {helper}recent(Landroid/widget/TextView;Ljava/lang/String;Ljava/lang/String;)V

    if-eqz v4, :cond_4''')

# Binding an enabled decoration used to detach the switch, then call its
# model-writing listener while findViewById could no longer find the switch.
hook('i1/d', '''    invoke-virtual {v3, v2}, Landroid/view/ViewGroup;->removeView(Landroid/view/View;)V

    .line 59
    invoke-virtual {v2, v1}, Landroidx/appcompat/widget/SwitchCompat;->setChecked(Z)V

    .line 60
    invoke-virtual {v3, v2}, Landroid/view/ViewGroup;->addView(Landroid/view/View;)V''',
     '''    const/4 v3, 0x0
    invoke-virtual {v2, v3}, Landroid/widget/CompoundButton;->setOnCheckedChangeListener(Landroid/widget/CompoundButton$OnCheckedChangeListener;)V
    invoke-virtual {v2, v1}, Landroidx/appcompat/widget/SwitchCompat;->setChecked(Z)V
    new-instance v3, Li1/d$p0;
    invoke-direct {v3, p0}, Li1/d$p0;-><init>(Li1/d;)V
    invoke-virtual {v2, v3}, Landroid/widget/CompoundButton;->setOnCheckedChangeListener(Landroid/widget/CompoundButton$OnCheckedChangeListener;)V''')

# A queued click can outlive a deletion or undo in the border list.
index = '''    :cond_0
    invoke-static {p2}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;

    move-result-object v0

    iput-object v0, p0, Li1/d;->w:Ljava/lang/Integer;'''
hook('i1/d', index, index.replace('    :cond_0', f'''    :cond_0
    if-ltz p2, :stale_border
    invoke-virtual {{p3}}, {element}->getBorders()Ljava/util/List;
    move-result-object v0
    invoke-interface {{v0}}, Ljava/util/List;->size()I
    move-result v0
    if-lt p2, v0, :valid_border
    :stale_border
    return-void
    :valid_border'''))

# During view restoration tab callbacks can run before K0/P0 install the
# parameter adapter. They refresh bindings again after setting the adapter.
for label, register, fallback in [
    ('cond_28', 'v3', '    return-void'),
    ('cond_0', 'v3', '    goto :cond_1'),
    ('cond_4', 'v2', '    invoke-static {}, Ljava/util/Collections;->emptyList()Ljava/util/List;\n    move-result-object v0\n    return-object v0'),
    ('cond_f', 'v2', '    invoke-static {}, Ljava/util/Collections;->emptyList()Ljava/util/List;\n    move-result-object v0\n    return-object v0'),
]:
    check = f'''    iget-object v1, p0, Li1/d;->v:Li1/d$b;

    if-nez v1, :{label}'''
    hook('i1/d', check + f'''

    invoke-static {{{register}}}, Lkotlin/jvm/internal/Intrinsics;->throwUninitializedPropertyAccessException(Ljava/lang/String;)V

    move-object v1, {'v7' if register == 'v3' else 'v4'}''', check + '\n' + fallback)
