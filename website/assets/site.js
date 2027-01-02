(function(){
  "use strict";
  document.documentElement.classList.add("js");

  // Reveal the app-preview screenshots only after their images are ready.
  var showcaseImages=document.querySelectorAll(".showcase-media img");
  showcaseImages.forEach(function(img){
    function revealImage(){
      window.requestAnimationFrame(function(){
        img.classList.add("is-loaded");
      });
    }
    if(img.complete&&img.naturalWidth>0){
      revealImage();
    }else{
      img.addEventListener("load",revealImage,{once:true});
      img.addEventListener("error",revealImage,{once:true});
    }
  });
  var menuButton=document.getElementById("menu-toggle");
  var menu=document.getElementById("nav-links");
  if(menuButton&&menu){
    menuButton.addEventListener("click",function(){
      var open=menuButton.getAttribute("aria-expanded")==="true";
      menuButton.setAttribute("aria-expanded",String(!open));
      menuButton.setAttribute("aria-label",open?"Open navigation menu":"Close navigation menu");
      menu.classList.toggle("is-open",!open);
    });
    menu.querySelectorAll("a").forEach(function(link){
      link.addEventListener("click",function(){
        menu.classList.remove("is-open");
        menuButton.setAttribute("aria-expanded","false");
        menuButton.setAttribute("aria-label","Open navigation menu");
      });
    });
    document.addEventListener("click",function(event){
      if(!menu.contains(event.target)&&!menuButton.contains(event.target)){
        menu.classList.remove("is-open");
        menuButton.setAttribute("aria-expanded","false");
        menuButton.setAttribute("aria-label","Open navigation menu");
      }
    });
  }

  var sectionNavLinks = menu ? Array.prototype.slice.call(menu.querySelectorAll("[data-nav-section]")) : [];
  if (sectionNavLinks.length) {
    function setActiveSection(sectionName) {
      sectionNavLinks.forEach(function (link) {
        if (link.getAttribute("data-nav-section") === sectionName) {
          link.setAttribute("aria-current", "page");
        } else {
          link.removeAttribute("aria-current");
        }
      });
    }

    function updateActiveSection() {
      var header = document.querySelector(".site-header");
      var marker = (header ? header.getBoundingClientRect().height : 68) + 36;
      var featureSection = document.getElementById("features");
      var downloadSection = document.getElementById("downloads");
      var platformsSection = document.getElementById("platforms");
      var activeSection = "home";

      if (featureSection && featureSection.getBoundingClientRect().top <= marker) {
        activeSection = "features";
      }
      if (downloadSection && downloadSection.getBoundingClientRect().top <= marker) {
        activeSection = "downloads";
      }
      if (platformsSection) {
        var platformsRect = platformsSection.getBoundingClientRect();
        if (platformsRect.top <= marker && platformsRect.bottom > marker) {
          activeSection = "platforms";
        }
      }
      setActiveSection(activeSection);
    }

    var activeSectionFrame = 0;
    function scheduleActiveSectionUpdate() {
      if (activeSectionFrame) return;
      activeSectionFrame = window.requestAnimationFrame(function () {
        activeSectionFrame = 0;
        updateActiveSection();
      });
    }

    window.addEventListener("scroll", scheduleActiveSectionUpdate, { passive: true });
    window.addEventListener("resize", scheduleActiveSectionUpdate);
    window.addEventListener("hashchange", scheduleActiveSectionUpdate);
    window.addEventListener("load", scheduleActiveSectionUpdate);
    scheduleActiveSectionUpdate();
  }

  var revealNodes=document.querySelectorAll(".reveal-item,.content-panel,.about-card,.donate-box");
  if("IntersectionObserver" in window&&!window.matchMedia("(prefers-reduced-motion: reduce)").matches){
    revealNodes.forEach(function(node){node.classList.add("reveal-item");});
    var observer=new IntersectionObserver(function(entries){
      entries.forEach(function(entry){
        if(entry.isIntersecting){
          entry.target.classList.add("is-visible");
          observer.unobserve(entry.target);
        }
      });
    },{threshold:.12});
    revealNodes.forEach(function(node){observer.observe(node);});
  }else{
    revealNodes.forEach(function(node){node.classList.add("is-visible");});
  }

  var copyButton=document.getElementById("copy-payid");
  var copyStatus=document.getElementById("copy-status");
  if(copyButton){
    copyButton.addEventListener("click",function(){
      var value=copyButton.getAttribute("data-copy")||"";
      var copyPromise=navigator.clipboard&&navigator.clipboard.writeText
        ?navigator.clipboard.writeText(value)
        :Promise.reject(new Error("Clipboard unavailable"));
      copyPromise.then(function(){
        copyButton.textContent="Copied";
        if(copyStatus)copyStatus.textContent="Binance Pay ID copied.";
      }).catch(function(){
        var field=document.getElementById("payid-value");
        if(field){
          var range=document.createRange();
          range.selectNodeContents(field);
          var selection=window.getSelection();
          if(selection){selection.removeAllRanges();selection.addRange(range);}
        }
        if(copyStatus)copyStatus.textContent="Select and copy the Pay ID above.";
      });
    });
  }

})();


/* Automatic copyright year: keep every footer on the current year only. */
(function updateFooterCopyrightYear() {
  var currentYear = String(new Date().getFullYear());
  document.querySelectorAll('footer').forEach(function (footer) {
    var walker = document.createTreeWalker(footer, NodeFilter.SHOW_TEXT);
    var node;
    while ((node = walker.nextNode())) {
      if (!node.nodeValue || node.nodeValue.indexOf('©') === -1) continue;
      node.nodeValue = node.nodeValue.replace(/(©\s*)(?:\d{4}(?:\s*[–—-]\s*\d{4})?)/, function (_match, prefix) {
        return prefix + currentYear;
      });
    }
  });
})();
