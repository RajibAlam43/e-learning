// Isolated browser API fixtures; run against the local frontend on :3024.
async page => {
  const origin='http://127.0.0.1:3024', id='11111111-1111-4111-8111-111111111111', second='22222222-2222-4222-8222-222222222222', semester='33333333-3333-4333-8333-333333333333';
  const course={courseId:id,courseTemplateId:second,title:'Arabic I',slug:'arabic-morning',status:'DRAFT',priceBdt:1500,credits:3,lessonCount:20,videoCount:8,quizCount:2,liveSessionCount:4,sections:[],instructors:[],categories:[]};
  const blueprint={...course,courseId:second,courseTemplateId:second,blueprint:true,studyMode:'COHORT_BASED',title:'Arabic I blueprint',priceBdt:null,lessonCount:12};
  const created=[],errors=[];
  page.on('pageerror',e=>errors.push(e.message)); page.on('dialog',d=>d.accept());
  await page.route('**/*',async route=>{
    const request=route.request(),url=new URL(request.url()),path=url.pathname,method=request.method();
    const reply=body=>route.fulfill({contentType:'application/json',headers:{'access-control-allow-origin':origin,'access-control-allow-credentials':'true','access-control-allow-headers':'*','access-control-allow-methods':'GET,POST,PUT,OPTIONS'},body:JSON.stringify(body)});
    if(method==='OPTIONS')return reply({});
    if(path==='/api/auth/refresh')return reply({accessToken:'admin-fixture-token'});
    if(path==='/me')return reply({id,fullName:'Admin',roles:['ADMIN']});
    if(request.resourceType()==='document'||request.headers().rsc||request.headers()['next-router-prefetch'])return route.continue();
    if(path==='/admin/courses/'+id)return reply(course);
    if(path==='/admin/course-blueprints/'+second)return reply(blueprint);
    if(path==='/admin/course-blueprints/'+second+'/offerings'){
      if(method==='POST'){const body=JSON.parse(request.postData());created.push(body);return reply({...course,slug:body.slug});}
      return reply([course]);
    }
    if(path==='/admin/semesters')return reply([{semesterId:semester,name:'Spring 2030',code:'SPRING-2030'}]);
    if(path.endsWith('/prerequisites'))return reply({requiredCourses:[]});
    if(path.startsWith('/admin/'))return reply([]);
    if(url.origin===origin)return route.continue();return reply([]);
  });
  await page.context().addCookies([{name:'session',value:'1',url:origin},{name:'locale',value:'en',url:origin},{name:'user_roles',value:encodeURIComponent('["ADMIN"]'),url:origin}]);
  await page.setViewportSize({width:390,height:900});
  await page.goto(origin+'/admin/course-blueprints/'+second);
  await page.getByRole('heading',{name:'Arabic I blueprint',exact:true}).waitFor();
  if(await page.getByRole('tab',{name:'Blueprint',exact:true}).count())throw Error('Redundant blueprint tab');
  if(await page.getByRole('tab',{name:'Instructors',exact:true}).count())throw Error('Blueprint has offering-only tabs');
  for(const source of ['empty','offering','blueprint']){
    await page.getByRole('tab',{name:'Offerings',exact:true}).click();
    await page.getByLabel('Starting content',{exact:true}).selectOption(source);
    if(source==='offering')await page.getByLabel('Source offering',{exact:true}).selectOption(id);
    await page.getByLabel('Semester',{exact:false}).selectOption(semester);
    await page.getByLabel('Unique offering slug *',{exact:true}).fill('arabic-'+source);
    if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth))throw Error('Offering editor overflows on mobile');
    const response = page.waitForResponse(r => r.url().endsWith('/admin/course-blueprints/'+second+'/offerings') && r.request().method()==='POST');
    await page.getByRole('button',{name:'Create offering',exact:true}).click();
    await response;
    await page.waitForURL(origin+'/admin/courses/'+id);
    await page.getByRole('tab',{name:'Instructors',exact:true}).waitFor();
    await page.goto(origin+'/admin/course-blueprints/'+second);
    await page.getByRole('heading',{name:'Arabic I blueprint',exact:true}).waitFor();
  }
  if(created.length!==3||created[0].copyContent!==false||created[1].sourceOfferingId!==id||created[2].copyContent!==true||created[2].sourceOfferingId)throw Error('Wrong copy-mode payload: '+JSON.stringify(created));
  if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth))throw Error('Offering editor overflows on mobile');
  if(errors.length)throw Error(errors.join('\n'));
  return{copyModes:created.map(x=>({copyContent:x.copyContent,sourceOfferingId:x.sourceOfferingId})),independentOfferingViews:true,errors};
}
