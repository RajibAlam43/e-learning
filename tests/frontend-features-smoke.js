// UI checks with the default-off feature flags. No purchases or schedules are submitted.
async page => {
 const browser=page.context().browser(),origin='http://localhost:3024',errors=[]
 const guest=await browser.newContext({viewport:{width:1200,height:900}})
 await guest.addCookies([{name:'locale',value:'en',domain:'localhost',path:'/'}])
 const tab=await guest.newPage();tab.on('pageerror',e=>errors.push(e.message))
 try {
  for(const path of ['/login','/signup','/checkout?courseId=9da2490a-4a28-4580-9395-e81d23dfda9e']){
   await tab.goto(origin+path)
   await tab.getByLabel('Email or mobile number',{exact:true}).waitFor()
   if(await tab.getByRole('button',{name:/Google/}).count())throw new Error('Google sign-in visible on '+path)
  }
  await tab.getByLabel('Email or mobile number',{exact:true}).fill('credits@preview.test')
  await tab.getByRole('button',{name:'Continue',exact:true}).click()
  await tab.getByLabel('Password',{exact:true}).fill('Learning123')
  await tab.getByRole('button',{name:'Sign in',exact:true}).click()
  await tab.getByRole('button',{name:'Pay 600 BDT with SSLCommerz',exact:true}).waitFor()
  if(await tab.getByRole('button',{name:/bKash/i}).count())throw new Error('bKash visible in checkout')
  await tab.setViewportSize({width:390,height:900})
  await tab.screenshot({path:'/private/tmp/feature-flags-checkout.png',fullPage:true})
 }finally{await guest.close()}
 const staff=await browser.newContext({viewport:{width:1200,height:900}})
 const admin=await staff.newPage();admin.on('pageerror',e=>errors.push(e.message))
 const id='11111111-1111-4111-8111-111111111111',blueprintId='22222222-2222-4222-8222-222222222222'
 const course={courseId:id,courseTemplateId:blueprintId,title:'Flag test course',slug:'flag-test',studyMode:'COHORT_BASED',status:'DRAFT',credits:3,categories:[],instructors:[],sections:[{sectionId:'section',title:'First section',position:1,status:'DRAFT',items:[{itemId:'class',itemType:'LIVE_CLASS',position:1,liveClass:{liveClassItemId:'class',title:'Unscheduled class',scheduled:false,provider:'ZOOM'}}]}]}
 await staff.addCookies([{name:'session',value:'1',url:origin},{name:'locale',value:'en',url:origin},{name:'user_roles',value:encodeURIComponent('["ADMIN"]'),url:origin}])
 await staff.route('**/*',async route=>{
  const req=route.request(),url=new URL(req.url()),path=url.pathname
  const reply=json=>route.fulfill({status:200,headers:{'access-control-allow-origin':origin,'access-control-allow-credentials':'true','access-control-allow-headers':'*','access-control-allow-methods':'GET,POST,PATCH,PUT,OPTIONS'},json})
  if(req.method()==='OPTIONS')return reply({})
  if(path==='/api/auth/refresh')return reply({accessToken:'feature-test'})
  if(path==='/me')return reply({id,fullName:'Preview Admin',roles:['ADMIN']})
  if(req.resourceType()==='document'||req.headers().rsc||req.headers()['next-router-prefetch'])return route.continue()
  if(path==='/admin/courses/'+id)return reply(course)
  if(path==='/admin/course-blueprints/'+blueprintId)return reply({...course,courseId:blueprintId,blueprint:true,sections:[]})
  if(path.endsWith('/prerequisites'))return reply({requiredCourses:[]})
  if(path==='/admin/live-classes')return reply({content:[],totalPages:1})
  if(path.startsWith('/admin/')||path==='/public/settings')return reply([])
  return route.continue()
 })
 try{
  await admin.goto(origin+'/admin/live-classes')
  await admin.getByRole('button',{name:'Create Class',exact:true}).click()
  const create=admin.getByRole('dialog')
  await create.getByRole('combobox').last().click()
  await admin.getByRole('option',{name:'Google Meet',exact:true}).waitFor()
  if(await admin.getByRole('option',{name:'Zoom',exact:true}).count())throw new Error('Zoom visible in class creation')
  await admin.goto(origin+'/admin/courses/'+id)
  await admin.getByRole('tab',{name:'Curriculum',exact:true}).click()
  await admin.getByRole('button',{name:'Schedule',exact:true}).click()
  const provider=admin.getByRole('dialog',{name:'Schedule live class',exact:true}).getByRole('combobox').last()
  if(await provider.inputValue()!=='GOOGLE_MEET')throw new Error('Hidden Zoom remains the scheduling default')
  if(await provider.locator('option[value="ZOOM"]').count())throw new Error('Zoom visible in course scheduling')
  await admin.screenshot({path:'/private/tmp/feature-flags-scheduling.png',fullPage:true})
  await admin.goto(origin+'/admin/course-blueprints/'+blueprintId)
  await admin.getByRole('button',{name:'Edit Course',exact:true}).waitFor()
  if(await admin.getByRole('button',{name:/Publish blueprint|Unpublish/}).count())throw new Error('Redundant blueprint status button remains')
  await admin.getByRole('button',{name:'Edit Course',exact:true}).click()
  await admin.getByRole('button',{name:'Save Changes',exact:true}).waitFor()
  if(errors.length)throw new Error(errors.join('\n'))
  return {passed:true,verified:['Google hidden in login/signup/checkout','bKash hidden in checkout','Zoom hidden in both scheduling forms','Google Meet default','blueprint saves retained without publish toggle']}
 }finally{await staff.close()}
}
