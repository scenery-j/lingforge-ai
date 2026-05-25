<template>
  <div ref="editorRef" class="code-mirror-viewer"></div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { EditorState, type Extension } from '@codemirror/state'
import { EditorView, keymap, lineNumbers } from '@codemirror/view'
import { defaultKeymap, history, historyKeymap } from '@codemirror/commands'
import { HighlightStyle, syntaxHighlighting } from '@codemirror/language'
import { javascript } from '@codemirror/lang-javascript'
import { html } from '@codemirror/lang-html'
import { css } from '@codemirror/lang-css'
import { json } from '@codemirror/lang-json'
import { markdown } from '@codemirror/lang-markdown'
import { vue } from '@codemirror/lang-vue'
import { tags } from '@lezer/highlight'

const props = withDefaults(
  defineProps<{
    content: string
    language?: string
  }>(),
  {
    content: '',
    language: 'text',
  },
)

const editorRef = ref<HTMLElement>()
let view: EditorView | null = null

const languageExtension = (language: string): Extension[] => {
  if (language === 'vue') return [vue()]
  if (language === 'typescript' || language === 'javascript') {
    return [javascript({ typescript: language === 'typescript' })]
  }
  if (language === 'html') return [html()]
  if (language === 'css') return [css()]
  if (language === 'json') return [json()]
  if (language === 'markdown') return [markdown()]
  return []
}

const editorTheme = EditorView.theme(
  {
    '&': {
      height: '100%',
      backgroundColor: '#0f172a',
      color: '#dbeafe',
    },
    '.cm-scroller': {
      overflow: 'auto',
      fontFamily: 'SFMono-Regular, Consolas, "Liberation Mono", Menlo, monospace',
      fontSize: '13px',
      lineHeight: '1.65',
    },
    '.cm-content, .cm-gutter': {
      minHeight: '100%',
    },
    '.cm-content': {
      caretColor: '#93c5fd',
      padding: '10px 0',
    },
    '.cm-line': {
      padding: '0 14px',
    },
    '.cm-gutters': {
      backgroundColor: '#0b1220',
      color: '#64748b',
      border: 'none',
      padding: '10px 0',
      userSelect: 'none',
    },
    '.cm-lineNumbers .cm-gutterElement': {
      minWidth: '36px',
      padding: '0 10px 0 12px',
      textAlign: 'right',
    },
    '.cm-activeLineGutter, .cm-activeLine': {
      backgroundColor: 'rgba(59, 130, 246, 0.12)',
    },
    '.cm-selectionBackground, &.cm-focused .cm-selectionBackground': {
      backgroundColor: 'rgba(96, 165, 250, 0.32)',
    },
    '.cm-matchingBracket, .cm-nonmatchingBracket': {
      backgroundColor: 'rgba(251, 191, 36, 0.18)',
      outline: '1px solid rgba(251, 191, 36, 0.35)',
    },
  },
  { dark: true },
)

const highlightTheme = HighlightStyle.define([
  { tag: tags.keyword, color: '#93c5fd', fontWeight: '600' },
  { tag: [tags.name, tags.deleted, tags.character, tags.propertyName, tags.macroName], color: '#dbeafe' },
  { tag: [tags.function(tags.variableName), tags.labelName], color: '#7dd3fc' },
  { tag: [tags.color, tags.constant(tags.name), tags.standard(tags.name)], color: '#fbbf24' },
  { tag: [tags.definition(tags.name), tags.separator], color: '#bfdbfe' },
  { tag: [tags.className, tags.number, tags.changed, tags.annotation, tags.modifier, tags.self, tags.namespace], color: '#c4b5fd' },
  { tag: [tags.typeName], color: '#5eead4' },
  { tag: [tags.operator, tags.operatorKeyword], color: '#e2e8f0' },
  { tag: [tags.url, tags.escape, tags.regexp, tags.link], color: '#67e8f9' },
  { tag: [tags.meta, tags.comment], color: '#94a3b8', fontStyle: 'italic' },
  { tag: [tags.strong], fontWeight: '700' },
  { tag: [tags.emphasis], fontStyle: 'italic' },
  { tag: [tags.strikethrough], textDecoration: 'line-through' },
  { tag: [tags.string, tags.inserted], color: '#86efac' },
  { tag: [tags.invalid], color: '#fecaca' },
  { tag: [tags.heading], color: '#f8fafc', fontWeight: '700' },
  { tag: [tags.atom, tags.bool, tags.special(tags.variableName)], color: '#fdba74' },
  { tag: [tags.tagName], color: '#60a5fa' },
  { tag: [tags.attributeName], color: '#fcd34d' },
])

const createEditor = () => {
  if (!editorRef.value) return
  view?.destroy()
  view = new EditorView({
    parent: editorRef.value,
    state: EditorState.create({
      doc: props.content || '',
      extensions: [
        history(),
        lineNumbers(),
        keymap.of([...defaultKeymap, ...historyKeymap]),
        EditorView.editable.of(false),
        EditorView.lineWrapping,
        editorTheme,
        syntaxHighlighting(highlightTheme),
        ...languageExtension(props.language || 'text'),
      ],
    }),
  })
}

watch(
  () => props.content,
  (content) => {
    if (!view) return
    const current = view.state.doc.toString()
    if (current === content) return
    view.dispatch({
      changes: {
        from: 0,
        to: view.state.doc.length,
        insert: content || '',
      },
    })
  },
)

watch(
  () => props.language,
  () => {
    createEditor()
  },
)

onMounted(createEditor)
onBeforeUnmount(() => {
  view?.destroy()
})
</script>

<style scoped>
.code-mirror-viewer {
  height: 100%;
  min-height: 0;
}
</style>
