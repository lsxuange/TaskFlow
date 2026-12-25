<template>
  <SpotlightCard class="task-card tf-lift" :class="{ compact }" @click="$emit('open', task.id)">
    <div class="card-tags">
      <TaskTag :value="task.status" />
      <TaskTag :value="task.priority" type="priority" :clickable="!busy" @click="$emit('priority', task)" />
    </div>
    <TfAction class="task-title" @click.stop="$emit('open', task.id)">{{ task.title }}</TfAction>
    <span v-if="task.description" class="task-description">{{ task.description }}</span>
    <div class="task-meta">
      <span>{{ task.categoryName || '无分类' }}</span>
      <span v-if="task.deadline" :class="{ overdue: isOverdue(task) }">{{ isOverdue(task) ? '已逾期 · ' : '截止 ' }}{{ task.deadline }}</span>
      <span v-else-if="task.planDate">计划 {{ task.planDate }}</span>
    </div>
    <div class="card-actions" @click.stop>
      <slot name="actions" :task="task" />
      <TfAction v-if="task.status !== 'IN_PROGRESS'" :disabled="busy" @click.stop="$emit('status', task, 'IN_PROGRESS')">
        {{ task.status === 'DONE' ? '回退进行中' : '开始执行' }}
      </TfAction>
      <TfAction v-if="task.status !== 'DONE'" class="complete" :disabled="busy" @click.stop="$emit('status', task, 'DONE')">
        <TfIcon type="checkmarkempty" size="15" color="currentColor" />完成任务
      </TfAction>
      <TfAction v-if="task.status !== 'TODO'" :disabled="busy" @click.stop="$emit('status', task, 'TODO')">回退待处理</TfAction>
    </div>
  </SpotlightCard>
</template>

<script setup>
import TaskTag from './TaskTag.vue'
import SpotlightCard from './SpotlightCard.vue'
import { isOverdue } from '../utils/task'

defineProps({ task: { type: Object, required: true }, busy: Boolean, compact: Boolean })
defineEmits(['open', 'priority', 'status'])
</script>

<style scoped>
.task-card { padding: 19px 22px; margin-bottom: 14px; }
.card-tags { display: flex; justify-content: space-between; align-items: center; gap: 6px; }
.card-actions .complete .tf-icon { height: 1.45em; }
.task-card .task-title { display: block; width: 100%; margin: 10px 0 6px; font-size: 17px; line-height: 1.5; font-weight: 650; white-space: normal; text-align: left; overflow-wrap: anywhere; }
.task-description { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; color: var(--tf-muted); font-size: 14px; white-space: pre-wrap; overflow-wrap: anywhere; }
.task-meta { display: flex; align-items: center; gap: 5px 14px; flex-wrap: wrap; margin-top: 12px; color: var(--tf-muted); font-size: 13px; overflow-wrap: anywhere; }
.overdue { color: var(--tf-warning); background: var(--tf-warm); border-radius: 6px; padding: 2px 6px; }
.card-actions { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 14px; padding-top: 12px; border-top: 1px solid #e7eff7; cursor: default; }
.card-actions :deep(.tf-action) { padding: 7px 12px; min-height: 34px; gap: 4px; font-size: 13px; background: #eff4f8; color: #425e74; }
.card-actions .tf-action.complete { color: #005d9f; background: #dfefff; font-weight: 600; }
.task-card.compact { padding: 15px 17px; }
.compact .task-title { font-size: 16px; }
.compact .task-description { -webkit-line-clamp: 1; }
.compact .card-actions { margin-top: 10px; padding-top: 0; border-top: none; }
.compact .card-actions :deep(.tf-action) { padding: 6px 9px; }
@media (hover: hover) and (pointer: fine) {
  .task-card .task-title:hover { color: var(--tf-cobalt-deep); }
  .card-actions :deep(.tf-action:not([disabled]):hover) { background: var(--tf-mist-blue); color: #004d86; }
}
@media (max-width: 767px) {
  .task-card, .task-card.compact { padding: 16px; margin-bottom: 12px; }
  .card-actions :deep(.tf-action) { min-height: 38px; }
}
</style>
