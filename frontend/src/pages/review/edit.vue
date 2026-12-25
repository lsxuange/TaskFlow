<template>
  <AppHeader />
  <div class="editor tf-page">
    <div class="tf-heading"><span class="tf-title">{{ id ? '编辑' : '新建' }}{{ form.reviewType==='DAILY'?'每日复盘':'事项复盘' }}</span></div>
    <EmptyState v-if="loadError" title="复盘加载失败" :description="loadError" action="重试" error @action="init"/>
    <span v-else-if="!ready" class="hint">加载中…</span>
    <template v-else>
      <div class="form-card tf-card">
        <div v-if="form.reviewType==='TASK'" class="field"><span>复盘标题 *</span><input v-model="form.title" maxlength="200" placeholder="这次想复盘什么？" :disabled="busy"/></div>
        <div class="field"><span>复盘日期 *</span>
          <TfDate :model-value="form.reviewDate" :disabled="busy" @update:model-value="changeDate($event)">
            <TfAction class="picker" :disabled="busy">{{ form.reviewDate }} <span>选择日期 ›</span></TfAction>
          </TfDate>
        </div>
        <div v-if="form.reviewType === 'TASK'" class="field">
          <span>关联任务（可选）</span>
          <TfAction class="picker" :disabled="busy" @click="openTasks"><span>{{ taskTitle || '不关联任务' }}</span><span class="link">选择 ›</span></TfAction>
          <TfAction v-if="form.taskId" class="tf-link" :disabled="busy" @click="clearTask">清空关联</TfAction>
        </div>
      </div>
      <div v-if="form.reviewType==='DAILY'" class="reference tf-card">
        <TfAction class="picker" :aria-expanded="expanded" @click="expanded=!expanded"><span>当天任务参考 · {{ form.reviewDate }}</span><span class="link">{{ expanded?'收起':'展开' }}</span></TfAction>
        <span v-if="checking" class="hint">正在检查该日复盘…</span>
        <span v-if="checkError" class="error" @click="loadDate">{{ checkError }} · 点击重试</span>
        <div v-if="conflict" class="conflict"><span>该日期已有每日复盘</span><button class="mini" :disabled="busy" @click="openConflict">打开已有复盘编辑</button></div>
        <template v-if="expanded"><span v-if="tasksLoading" class="hint">正在加载任务参考…</span><span v-else-if="tasksError" class="error" @click="loadDate">{{ tasksError }} · 点击重试</span><div v-else v-for="group in groups" :key="group.key" class="group"><span class="group-title">{{ group.label }}（{{ related[group.key]?.length || 0 }}）</span><span v-if="!related[group.key]?.length" class="hint">暂无任务</span><span v-for="task in related[group.key] || []" :key="task.id" class="task-reference">{{ task.title }}</span></div></template>
      </div>
      <div class="form-card tf-card"><div v-for="[key,label] in fields" :key="key" class="field"><span>{{ label }}</span><textarea v-model="form[key]" :maxlength="2000" :disabled="busy" :placeholder="`记录${label}`" rows="1"/><span class="counter">{{ (form[key] || '').length }}/2000</span></div></div>
      <span v-if="saveError" class="error">{{ saveError }}</span>
      <TfAction class="save tf-btn tf-btn-primary" :disabled="busy || checking || !!conflict || !!checkError" @click="save">{{ busy?'保存中…':'保存复盘' }}</TfAction>
    </template>
    <TfPopup ref="taskPopup" title="选择关联任务">
      <div class="task-picker">
        <div class="picker">
          <span class="title">选择关联任务</span>
          <TfAction class="link" @click="taskPopup.close()">关闭</TfAction>
        </div>
        <div class="task-search">
          <input v-model="taskKeyword" maxlength="200" placeholder="搜索任务" @keyup.enter="loadTasks(true)" />
          <button class="mini" @click="loadTasks(true)">搜索</button>
        </div>
        <TfAction class="link" @click="chooseTask(null)">不关联任务</TfAction>
        <div class="scroll-y task-scroll" @scroll.passive="nearBottom($event.target) && loadTasks(false)">
          <TfAction v-for="task in taskItems" :key="task.id" class="task-option" @click="chooseTask(task)">
            {{ task.title }}<span v-if="form.taskId === task.id" class="link"> ✓</span>
          </TfAction>
          <TfAction v-if="taskError" class="error" @click="loadTasks(taskPage === 0)">{{ taskError }} · 点击重试</TfAction>
          <TfAction v-else class="hint" @click="loadTasks(false)">
            {{ taskLoading ? '加载中…' : taskItems.length < taskTotal ? '加载更多' : taskItems.length ? '已经到底了' : '暂无任务' }}
          </TfAction>
        </div>
      </div>
    </TfPopup>
  </div>
</template>

<script setup>
import TfDate from '../../components/TfDate.vue'
import TfPopup from '../../components/TfPopup.vue'
import { useRouter, useRoute } from 'vue-router'
import { useBack } from '../../utils/navigation'
import { nearBottom } from '../../composables/pageScroll'
import { ref, reactive, computed, onMounted, onBeforeUnmount } from 'vue'
import EmptyState from '../../components/EmptyState.vue'
import { getReview, createReview, updateReview, getDailyReview, getReviewTasks } from '../../api/review'
import { listTasks, getTask } from '../../api/task'
import { todayShanghai, confirmAction } from '../../utils/task'
import { parseDate } from '../../utils/schedule'
import { reviewFields, validateReview, reviewPayload } from '../../utils/review'

const router = useRouter()
const route = useRoute()
const backFromReview = useBack('/pages/review/list')
const id=ref(null),original=ref(null),form=reactive({reviewType:'DAILY',reviewDate:todayShanghai(),title:'',taskId:null}),ready=ref(false),loadError=ref(''),busy=ref(false),saveError=ref('')
const fields=computed(()=>reviewFields(form.reviewType)),taskTitle=ref(''),expanded=ref(false),related=ref({}),checking=ref(false),checkError=ref(''),conflict=ref(null),tasksLoading=ref(false),tasksError=ref('')
const groups=[{key:'planned',label:'当天计划'},{key:'completed',label:'当天完成'},{key:'unfinished',label:'当天未完成'},{key:'createdToday',label:'当天创建'}]
const taskPopup=ref(null),taskKeyword=ref(''),taskItems=ref([]),taskPage=ref(0),taskTotal=ref(0),taskLoading=ref(false),taskError=ref('')
const entry = route.query
let dateSequence=0,taskSequence=0,initSequence=0
onMounted(init)
onBeforeUnmount(()=>{dateSequence++;taskSequence++;initSequence++})
async function init(){
  const seq=++initSequence;ready.value=false;loadError.value=''
  try{
    if (entry.id) {
      if (!/^[1-9]\d*$/.test(entry.id)) throw Error('无效的复盘编号')
      const value = await getReview(entry.id)
      if (seq !== initSequence) return
      id.value = value.id
      original.value = value
      Object.assign(form, value)
      taskTitle.value = value.taskTitle || ''
    } else {
      if (!['DAILY', 'TASK'].includes(entry.type)) throw Error('请选择有效的复盘类型')
      form.reviewType = entry.type
      form.reviewDate = entry.date || todayShanghai()
      if (!parseDate(form.reviewDate)) throw Error('复盘日期无效')
      if (form.reviewType === 'TASK' && entry.taskId) {
        if (!/^[1-9]\d*$/.test(entry.taskId)) throw Error('无效的任务编号')
        const task = await getTask(entry.taskId)
        if (seq !== initSequence) return
        form.taskId = task.id
        taskTitle.value = task.title
      }
    }
    ready.value = true
    if (form.reviewType === 'DAILY') await loadDate()
  }catch(e){if(seq===initSequence)loadError.value=e.message}
}
function changeDate(value){if(busy.value)return;form.reviewDate=value;saveError.value='';if(form.reviewType==='DAILY')loadDate()}
async function loadDate(){
  const seq=++dateSequence,day=form.reviewDate
  conflict.value=null;checkError.value='';tasksError.value='';related.value={};checking.value=true;tasksLoading.value=true
  await Promise.all([
    (async()=>{try{const value=await getDailyReview(day);if(seq===dateSequence)conflict.value=value&&value.id!==id.value?value:null}catch(e){if(seq===dateSequence)checkError.value=e.message}finally{if(seq===dateSequence)checking.value=false}})(),
    (async()=>{try{const value=await getReviewTasks(day);if(seq===dateSequence)related.value=value}catch(e){if(seq===dateSequence)tasksError.value=e.message}finally{if(seq===dateSequence)tasksLoading.value=false}})()
  ])
}
async function openConflict(){if(!conflict.value)return;if(await confirmAction('打开已有复盘','将打开该日期已有的每日复盘，当前未保存内容不会保存。'))router.replace(`/pages/review/edit?id=${conflict.value.id}`)}
function openTasks(){if(busy.value)return;taskPopup.value.open();loadTasks(true)}
function clearTask(){if(busy.value)return;form.taskId=null;taskTitle.value=''}
function chooseTask(task){if(busy.value)return;form.taskId=task?.id||null;taskTitle.value=task?.title||'';taskPopup.value.close()}
async function loadTasks(reset){
  if(!reset&&(taskLoading.value||taskItems.value.length>=taskTotal.value))return
  const seq=++taskSequence,next=reset?1:taskPage.value+1;taskLoading.value=true;taskError.value='';if(reset){taskItems.value=[];taskPage.value=0}
  try{const result=await listTasks({page:next,pageSize:10,...(taskKeyword.value?{keyword:taskKeyword.value}:{})});if(seq!==taskSequence)return;taskItems.value=reset?result.records:[...taskItems.value,...result.records];taskTotal.value=result.total;taskPage.value=next}
  catch(e){if(seq===taskSequence)taskError.value=e.message}finally{if(seq===taskSequence)taskLoading.value=false}
}
async function save(){
  if(busy.value||!ready.value||checking.value||conflict.value||checkError.value)return
  saveError.value=validateReview(form);if(saveError.value)return
  busy.value=true
  try{const payload=reviewPayload(form,original.value);if(id.value)await updateReview(id.value,payload);else await createReview(payload);backFromReview()}
  catch(e){saveError.value=e.message;if(e.statusCode===409&&form.reviewType==='DAILY')await loadDate()}
  finally{busy.value=false}
}
</script>
<style scoped>
.editor{padding:0.875rem 0.875rem 1.875rem}.title{font-size:1.0625rem;font-weight:700}.form-card,.reference{padding:0.8125rem;margin-top:0.75rem}.field{margin-bottom:0.75rem}.field>span:first-child{display:block;font-size:0.84375rem;font-weight:600;margin-bottom:0.5rem}.field input,.field textarea{box-sizing:border-box;background:#f7f8fa;border-radius:0.25rem;padding:0.625rem;font-size:0.875rem;width:100%;min-height:2.625rem}.field textarea{min-height:calc(5.9375rem + 2px);line-height:1.6}.picker{display:flex;justify-content:space-between;align-items:center;gap:0.625rem;font-size:0.8125rem;padding:0.5rem 0;overflow-wrap:anywhere}.picker>span:first-child{min-width:0}.picker>span:last-child{flex-shrink:0}.link{color:#038dec}.hint,.error{display:block;font-size:0.78125rem;padding:0.5rem 0;overflow-wrap:anywhere}.hint{color:#86909c}.error{color:#b33a32}.counter{display:block;text-align:right;color:#86909c;font-size:0.6875rem;margin-top:0.25rem}.save{margin-top:0.9375rem;background:#038dec;color:#fff}.conflict{padding:0.5625rem;background:#fff5e7;color:#8d5a13;border-radius:0.25rem;font-size:0.8125rem}.conflict button{margin-top:0.5rem}.group{border-top:0.03125rem solid #eee;padding:0.5625rem 0}.group-title{font-weight:600;font-size:0.8125rem}.task-reference{display:block;padding-top:0.375rem;font-size:0.78125rem;overflow-wrap:anywhere}.task-picker{background:#fff;padding:0.875rem 0.875rem calc(0.875rem + env(safe-area-inset-bottom));border-radius:0.625rem 0.625rem 0 0}.task-search{display:flex;align-items:center;gap:0.5rem;margin:0.5625rem 0}.task-search input{flex:1;min-width:0;background:#f7f8fa;padding:0.5rem}.task-scroll{height:45vh;margin-top:0.625rem}.task-option{padding:0.75rem 0;border-bottom:0.03125rem solid #eee;overflow-wrap:anywhere}
.task-scroll .task-option { display: block; width: 100%; text-align: left; }
.task-search input { height: 38px; }
.editor .save { width: 100%; margin-top: 20px; }
.editor .tf-action.picker { width: 100%; justify-content: space-between; text-align: left; white-space: normal; font-size: 14px; }
.editor .hint, .editor .counter { color: var(--tf-muted); }
.editor .link { color: var(--tf-cobalt-deep); cursor: pointer; }
.editor .field input, .editor .field textarea { background: #f6fbff; border: 1px solid var(--tf-line); border-radius: 11px; }
@media (min-width: 768px) {
  .editor { --tf-content-width: 840px; padding: 32px 28px 56px; }
  .form-card, .reference { padding: 22px 26px; margin-top: 16px; }
  .field > span:first-child { font-size: 15px; }
  .field:last-child { margin-bottom: 0; }
  .editor .save { min-width: 140px; }
  .task-picker { max-width: 720px; margin: 0 auto; }
}
</style>
